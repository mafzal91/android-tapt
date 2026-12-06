package com.linute.linute.LoginAndSignup;

import static org.junit.Assert.assertEquals;

import com.linute.linute.R;

import org.junit.Test;

import java.util.Locale;

public class ForgotPasswordFragmentTest {
    @Test
    public void emailIsTrimmedAndLowercasedIndependentlyOfDeviceLocale() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("tr", "TR"));
            assertEquals("tester+i@example.com",
                    ForgotPasswordFragment.normalizeResetEmail("  Tester+I@EXAMPLE.COM  "));
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    public void aConfirmedEmailRequestOpensTheCodeForm() {
        assertEquals(0, ForgotPasswordFragment.resetEmailError(200, "{\"reset\":true}"));
    }

    @Test
    public void aNonEmailAccountDoesNotOpenTheCodeForm() {
        assertEquals(R.string.forgot_password_external_account,
                ForgotPasswordFragment.resetEmailError(200, "{\"reset\":false}"));
    }

    @Test
    public void anUnknownAccountShowsTheMissingAccountError() {
        assertEquals(R.string.forgot_password_unknown_email,
                ForgotPasswordFragment.resetEmailError(404, "{\"reset\":false}"));
    }

    @Test
    public void knownFailuresShowDistinctMessages() {
        assertEquals(R.string.forgot_password_invalid_request,
                ForgotPasswordFragment.resetEmailError(400, "{\"reset\":false}"));
        assertEquals(R.string.forgot_password_rate_limited,
                ForgotPasswordFragment.resetEmailError(429, "{}"));
        assertEquals(R.string.forgot_password_send_failed,
                ForgotPasswordFragment.resetEmailError(500, "{\"error\":\"mail failed\"}"));
    }

    @Test
    public void unexpectedBodiesShowTheGenericError() {
        assertEquals(R.string.error_communicating_server,
                ForgotPasswordFragment.resetEmailError(404, "Missing route"));
        assertEquals(R.string.error_communicating_server,
                ForgotPasswordFragment.resetEmailError(200, "{}"));
        assertEquals(R.string.error_communicating_server,
                ForgotPasswordFragment.resetEmailError(200, "invalid response"));
    }
}
