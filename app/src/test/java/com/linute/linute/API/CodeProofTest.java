package com.linute.linute.API;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.ViewFlipper;

import androidx.fragment.app.Fragment;

import com.linute.linute.LoginAndSignup.PreLoginActivity;
import com.linute.linute.LoginAndSignup.SignUpFragments.SignUpEmailFragment;
import com.linute.linute.LoginAndSignup.SignUpFragments.SignUpInfo;
import com.linute.linute.LoginAndSignup.SignUpFragments.SignUpParentFragment;
import com.linute.linute.LoginAndSignup.SignUpFragments.SignUpPinFragment;
import com.linute.linute.LoginAndSignup.SignUpFragments.SignUpProfilePicture;
import com.linute.linute.MainContent.Settings.ChangeEmailActivity;
import com.linute.linute.MainContent.Settings.ChangePhoneActivity;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLog;
import org.robolectric.shadows.ShadowToast;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;

import okhttp3.Request;

/** The confirmation from the code screen goes along with what it is for, and nowhere else. */
@RunWith(RobolectricTestRunner.class)
@Config(application = android.app.Application.class)
public class CodeProofTest {

    private static final String PROOF = "proof-1234";
    private static final String RIGHT = "{\"confirm\":true,\"proof\":\"" + PROOF + "\"}";
    private static final String RIGHT_AT_SIGN_UP = "{\"confirm\":true,\"proof\":\"" + PROOF
            + "\",\"assignedCollege\":{\"id\":\"c1\",\"name\":\"Some College\"}}";
    private static final String STALE = "That code went stale. Grab a fresh one and try again.";
    private static final String NOT_CONFIRMED = "Confirm your email address first.";
    private static final String REFUSED = "{\"error\":\"" + NOT_CONFIRMED + "\"}";
    private static final String ACCOUNT = "{\"id\":\"me\",\"email\":\"new@tapt.test\",\"phone\":\"+15555550123\"}";

    @Rule
    public final FakeServer mServer = new FakeServer();

    private final PrintStream mRealErr = System.err;
    private final ByteArrayOutputStream mErr = new ByteArrayOutputStream();

    /** A stack trace goes to the log on a phone. */
    @Before
    public void watchTheLog() {
        System.setErr(new PrintStream(mErr, true));
    }

    @After
    public void theProofIsNeverLoggedOrSaved() {
        System.setErr(mRealErr);
        for (ShadowLog.LogItem item : ShadowLog.getLogs()) assertNoProof(item.msg + item.throwable);
        assertNoProof(mErr.toString());
        for (String name : new String[]{LinuteConstants.SHARED_PREF_NAME, LinuteConstants.SHARED_TEMP_NAME}) {
            assertNoProof(FakeServer.context().getSharedPreferences(name, Context.MODE_PRIVATE).getAll().toString());
        }
    }

    private static void assertNoProof(String text) {
        assertFalse(text, text.contains(PROOF));
    }

    private static void waitFor(String what, Callable<Boolean> condition) throws Exception {
        for (int i = 0; i < 1000; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            if (condition.call()) {
                // What came along with it must not reach the next test
                shadowOf(Looper.getMainLooper()).idle();
                return;
            }
            Thread.sleep(10);
        }
        throw new AssertionError("never happened: " + what);
    }

    private static void assertToast(String text) throws Exception {
        waitFor("a toast", () -> ShadowToast.getTextOfLatestToast() != null);
        assertEquals(text, ShadowToast.getTextOfLatestToast().trim());
    }

    private static String genericError() {
        return FakeServer.context().getString(R.string.error_communicating_server).trim();
    }

    // Reading it

    @Test
    public void aMissingOrEmptyProofIsNone() throws Exception {
        assertEquals("p", CodeProof.from(new JSONObject("{\"proof\":\"p\"}")));
        assertNull(CodeProof.from(new JSONObject("{\"confirm\":true}")));
        assertNull(CodeProof.from(new JSONObject("{\"proof\":null}")));
        assertNull(CodeProof.from(new JSONObject("{\"proof\":\"\"}")));
    }

    // Changing the email

    private Activity changeEmail(String confirmed) throws Exception {
        ChangeEmailActivity activity = Robolectric.buildActivity(ChangeEmailActivity.class).setup().get();
        ((EditText) activity.findViewById(R.id.changeemail_text)).setText("new@tapt.test");
        activity.findViewById(R.id.changeemail_save_button).performClick();
        mServer.next();
        mServer.next();
        ViewFlipper steps = activity.findViewById(R.id.changeemail_view_flipper);
        waitFor("the code screen", () -> steps.getDisplayedChild() == 1);

        ((EditText) activity.findViewById(R.id.changeemail_pin_code)).setText("1234");
        mServer.answer(200, confirmed);
        return activity;
    }

    private void saveEmail(Activity activity) throws Exception {
        activity.findViewById(R.id.changeemail_check_verify).performClick();
        mServer.assertSent("POST", "users/confirm-pincode/", "{\"email\":\"new@tapt.test\",\"pinCode\":\"1234\"}");
    }

    @Test
    public void aNewEmailIsSavedWithTheProof() throws Exception {
        Activity activity = changeEmail(RIGHT);
        mServer.answer(200, ACCOUNT);
        saveEmail(activity);

        mServer.assertSent("PUT", "users/me/", "{\"email\":\"new@tapt.test\",\"proof\":\"" + PROOF + "\"}");
        waitFor("the end", activity::isFinishing);
        assertEquals("new@tapt.test", FakeServer.preferences().getString("email", null));
    }

    /** The server on air today, and an answer that can't be read. */
    @Test
    public void withoutAProofTheEmailIsSavedAsBefore() throws Exception {
        for (String answer : new String[]{"{\"confirm\":true}", "", RIGHT.substring(0, RIGHT.length() - 1)}) {
            FakeServer.preferences().edit().remove("email").commit();
            Activity activity = changeEmail(answer);
            mServer.answer(200, ACCOUNT);
            saveEmail(activity);

            mServer.assertSent("PUT", "users/me/", "{\"email\":\"new@tapt.test\"}");
            waitFor("the end", activity::isFinishing);
        }
    }

    @Test
    public void theEmailThatWasConfirmedIsSavedAndNotWhatIsInTheField() throws Exception {
        Activity activity = changeEmail(RIGHT);
        ((EditText) activity.findViewById(R.id.changeemail_text)).setText("other@tapt.test");
        mServer.answer(200, ACCOUNT);
        saveEmail(activity);

        mServer.assertSent("PUT", "users/me/", "{\"email\":\"new@tapt.test\",\"proof\":\"" + PROOF + "\"}");
        waitFor("the end", activity::isFinishing);
    }

    @Test
    public void aStaleProofForTheEmailSaysSo() throws Exception {
        Activity activity = changeEmail(RIGHT);
        mServer.answer(412, REFUSED);
        saveEmail(activity);

        assertToast(STALE);
        assertFalse(activity.isFinishing());
        assertNull(FakeServer.preferences().getString("email", null));
    }

    @Test
    public void otherFailuresOfTheEmailSayWhatTheySaidBefore() throws Exception {
        Activity activity = changeEmail(RIGHT);
        mServer.answer(409, REFUSED);
        saveEmail(activity);
        assertToast(genericError());
        mServer.next(); // the refused change

        ShadowToast.reset();
        activity = changeEmail("{\"confirm\":true}");
        mServer.answer(412, REFUSED);
        saveEmail(activity);
        assertToast(genericError());
    }

    // Changing the phone number

    private Activity changePhone(String confirmed, int status, String answer) throws Exception {
        FakeServer.context().getSharedPreferences(LinuteConstants.SHARED_TEMP_NAME, Context.MODE_PRIVATE).edit()
                .putString("tempPhone", "+15555550123").commit();
        ChangePhoneActivity activity = Robolectric.buildActivity(ChangePhoneActivity.class).setup().get();
        ((EditText) activity.findViewById(R.id.changePhone_code)).setText("123456");
        mServer.answer(200, confirmed);
        mServer.answer(status, answer);
        activity.findViewById(R.id.changePhone_save_button).performClick();
        mServer.assertSent("POST", "users/confirm-pincode/", "{\"phone\":\"+15555550123\",\"pinCode\":\"123456\"}");
        return activity;
    }

    @Test
    public void aNewPhoneNumberIsSavedWithTheProof() throws Exception {
        Activity activity = changePhone(RIGHT, 200, ACCOUNT);

        mServer.assertSent("PUT", "users/me/", "{\"phone\":\"+15555550123\",\"proof\":\"" + PROOF + "\"}");
        waitFor("the end", activity::isFinishing);
    }

    @Test
    public void thePhoneNumberThatWasConfirmedIsSavedAndNotWhatIsInTheField() throws Exception {
        FakeServer.preferences().edit().putString("phone", "+15555550199").commit();
        Activity activity = changePhone(RIGHT, 200, ACCOUNT);

        assertEquals("+15555550199", ((EditText) activity.findViewById(R.id.changePhone_phone)).getText().toString());
        mServer.assertSent("PUT", "users/me/", "{\"phone\":\"+15555550123\",\"proof\":\"" + PROOF + "\"}");
        waitFor("the end", activity::isFinishing);
    }

    @Test
    public void withoutAProofThePhoneNumberIsSavedAsBefore() throws Exception {
        Activity activity = changePhone("{\"confirm\":true}", 200, ACCOUNT);

        mServer.assertSent("PUT", "users/me/", "{\"phone\":\"+15555550123\"}");
        waitFor("the end", activity::isFinishing);
    }

    @Test
    public void aStaleProofForThePhoneNumberSaysSo() throws Exception {
        Activity activity = changePhone(RIGHT, 412, REFUSED);

        assertToast(STALE);
        assertFalse(activity.isFinishing());
    }

    @Test
    public void otherFailuresOfThePhoneNumberSayWhatTheySaidBefore() throws Exception {
        changePhone(RIGHT, 409, REFUSED);
        assertToast(genericError());
        mServer.next(); // the refused change

        ShadowToast.reset();
        changePhone("{\"confirm\":true}", 412, REFUSED);
        assertToast(genericError());
    }

    // Signing up

    private PreLoginActivity mSignUp;
    private SignUpParentFragment mSteps;
    private SignUpInfo mInfo;

    private void startSignUp() {
        FakeServer.preferences().edit().clear().commit();
        mInfo = new SignUpInfo();
        mInfo.setEmail("new@tapt.test");
        mInfo.setPassword("secret");
        mInfo.setFirstName("Jo");
        mInfo.setLastName("Doe");
        mSignUp = Robolectric.buildActivity(PreLoginActivity.class).setup().get();
        mSteps = SignUpParentFragment.newInstance(mInfo);
        mSignUp.addFragment(mSteps);
        mSignUp.getSupportFragmentManager().executePendingTransactions();
    }

    private void enterSignUpCode(String confirmed) throws Exception {
        startSignUp();
        mSteps.addFragment(SignUpPinFragment.newInstance(), SignUpPinFragment.TAG);
        mSteps.getChildFragmentManager().executePendingTransactions();
        checkSignUpCode(confirmed);
    }

    private void checkSignUpCode(String confirmed) throws Exception {
        View screen = step(SignUpPinFragment.TAG);
        ((EditText) screen.findViewById(R.id.pincode)).setText("1234");
        mServer.answer(200, confirmed);
        screen.findViewById(R.id.confirm).performClick();
        mServer.next();
    }

    private View step(String tag) throws Exception {
        waitFor(tag, () -> {
            Fragment step = mSteps.getChildFragmentManager().findFragmentByTag(tag);
            return step != null && step.isResumed() && step.getView() != null;
        });
        return mSteps.getChildFragmentManager().findFragmentByTag(tag).getView();
    }

    /** What goes out as the account. */
    private JSONObject finish(int status, String answer) throws Exception {
        View screen = step(SignUpProfilePicture.TAG);
        mServer.answer(status, answer);
        screen.findViewById(R.id.create).performClick();
        Request request = mServer.next();
        assertEquals(FakeServer.ROOT + "users/", request.url().toString());
        return new JSONObject(FakeServer.body(request));
    }

    @Test
    public void theAccountIsMadeWithTheProof() throws Exception {
        enterSignUpCode(RIGHT_AT_SIGN_UP);
        JSONObject account = finish(200, ACCOUNT);

        assertEquals(PROOF, account.getString("proof"));
        assertEquals("new@tapt.test", account.getString("email"));
        waitFor("the end", mSignUp::isFinishing);
        assertNull("forgotten when the account exists", mInfo.getProof());
    }

    private void enterEmail(String email) {
        SignUpEmailFragment screen = new SignUpEmailFragment();
        mSteps.addFragment(screen, "email");
        mSteps.getChildFragmentManager().executePendingTransactions();
        screen.checkEmail(email, "secret");
    }

    private void arrive(CountDownLatch answer) throws Exception {
        answer.countDown();
        waitFor("the end of the call", mServer::isDone);
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void aLateAnswerForAnEarlierEmailChangesNothing() throws Exception {
        startSignUp();
        CountDownLatch late = mServer.lateAnswer(200, "{}");
        enterEmail("old@tapt.test");
        mServer.next();
        mSteps.backPressed();

        enterEmail("new@tapt.test");
        step(SignUpPinFragment.TAG);
        mServer.next(); // may it sign up
        mServer.next(); // the code
        arrive(late);
        mServer.assertNothingMore();
        assertEquals("new@tapt.test", mInfo.getEmail());

        checkSignUpCode(RIGHT_AT_SIGN_UP);
        JSONObject account = finish(200, ACCOUNT);
        assertEquals("new@tapt.test", account.getString("email"));
        assertEquals(PROOF, account.getString("proof"));
        waitFor("the end", mSignUp::isFinishing);
    }

    @Test
    public void aProofThatComesAfterGoingBackIsNotKept() throws Exception {
        startSignUp();
        mSteps.addFragment(SignUpPinFragment.newInstance(), SignUpPinFragment.TAG);
        View screen = step(SignUpPinFragment.TAG);
        ((EditText) screen.findViewById(R.id.pincode)).setText("1234");
        CountDownLatch late = mServer.lateAnswer(200, RIGHT_AT_SIGN_UP);
        screen.findViewById(R.id.confirm).performClick();
        mServer.next();
        mSteps.backPressed();
        mSteps.getChildFragmentManager().executePendingTransactions();
        arrive(late);
        assertNull(mInfo.getProof());
        assertNull(mSteps.getChildFragmentManager().findFragmentByTag(SignUpProfilePicture.TAG));
    }

    @Test
    public void withoutAProofTheAccountIsMadeAsBefore() throws Exception {
        enterSignUpCode(RIGHT_AT_SIGN_UP.replace("\"proof\":\"" + PROOF + "\",", ""));
        JSONObject account = finish(200, ACCOUNT);

        assertFalse(account.has("proof"));
        waitFor("the end", mSignUp::isFinishing);
    }

    @Test
    public void aStaleProofForTheAccountSaysSoAndANewCodeHelps() throws Exception {
        enterSignUpCode(RIGHT_AT_SIGN_UP);
        finish(412, REFUSED);
        assertToast(STALE);

        mSteps.backPressed();
        step(SignUpPinFragment.TAG);
        assertNull("forgotten on the way back to the code", mInfo.getProof());

        checkSignUpCode(RIGHT_AT_SIGN_UP.replace(PROOF, "newer"));
        assertEquals("newer", finish(200, ACCOUNT).getString("proof"));
        waitFor("the end", mSignUp::isFinishing);
    }

    @Test
    public void otherFailuresOfTheAccountSayWhatTheySaidBefore() throws Exception {
        enterSignUpCode(RIGHT_AT_SIGN_UP);
        finish(403, "{\"error\":\"Invite only\"}");
        assertToast("Invite only");
        assertNotNull("the next try needs it", mInfo.getProof());

        ShadowToast.reset();
        enterSignUpCode(RIGHT_AT_SIGN_UP.replace("\"proof\":\"" + PROOF + "\",", ""));
        finish(412, REFUSED);
        assertToast(NOT_CONFIRMED);
    }

    /** The error for a broken answer quotes the answer. */
    @Test
    public void aBrokenAnswerIsNotLogged() throws Exception {
        enterSignUpCode(RIGHT_AT_SIGN_UP.substring(0, RIGHT_AT_SIGN_UP.length() - 1));
        assertToast(genericError());
    }
}
