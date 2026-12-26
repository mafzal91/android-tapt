package com.linute.linute.API;

import static com.linute.linute.API.FakeServer.IGNORE;
import static com.linute.linute.API.FakeServer.context;
import static org.junit.Assert.assertThrows;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONArray;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import java.io.File;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** What the chat requests send. */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class)
public class LSDKChatTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    @Rule
    public final TemporaryFolder mFolder = new TemporaryFolder();

    private static final Map<String, Object> PARAMS = Collections.singletonMap("room", "r1");

    @Test
    public void reads() throws Exception {
        LSDKChat chat = new LSDKChat(context());

        chat.getRoom("r1", new HashMap<>(), IGNORE);
        mServer.assertGet("rooms/r1");

        chat.getRooms(PARAMS, IGNORE);
        mServer.assertGet("rooms", "room=r1");

        chat.getUsers(PARAMS, IGNORE);
        mServer.assertGet("friends", "room=r1");

        chat.getChat(PARAMS, IGNORE);
        mServer.assertGet("messages", "room=r1");
    }

    @Test
    public void withoutARoomId() throws Exception {
        LSDKChat chat = new LSDKChat(context());

        chat.getRoom(null, new HashMap<>(), IGNORE);
        mServer.assertGet("rooms");

        chat.setGroupNameAndPhoto(null, "Us", null, IGNORE);
        mServer.assertSent("PUT", "/rooms/null/", "{\"name\":\"Us\"}");

        assertThrows(NullPointerException.class,
                () -> chat.getChat(Collections.singletonMap("room", null), IGNORE));
        mServer.assertNothingMore();
    }

    @Test
    public void searchesAndPastMessages() throws Exception {
        LSDKChat chat = new LSDKChat(context());

        Map<String, Object> search = new HashMap<>();
        search.put("fullName", "Jo");
        search.put("users", new JSONArray().put("u1"));
        chat.getUsersAndRooms(search, IGNORE);
        mServer.assertSent("POST", "rooms/search/", "{\"fullName\":\"Jo\",\"users\":[\"u1\"]}");

        chat.getPastMessages(new JSONArray().put("u1").put("me"), IGNORE);
        mServer.assertSent("POST", "rooms/", "{\"users\":[\"u1\",\"me\"]}");
    }

    @Test
    public void groupName() throws Exception {
        // the two slashes are what the app has always sent
        new LSDKChat(context()).setGroupNameAndPhoto("r1", "Us", null, IGNORE);
        mServer.assertSent("PUT", "/rooms/r1/", "{\"name\":\"Us\"}");
    }

    @Test
    public void groupPhoto() throws Exception {
        File photo = mFolder.newFile("photo.jpg");
        Files.write(photo.toPath(), new byte[]{1, 2, 3});

        new LSDKChat(context()).setGroupNameAndPhoto("r1", null, photo.getPath(), IGNORE);
        mServer.assertSent("PUT", "/rooms/r1/", "{\"image\":\"AQID\"}");

        new LSDKChat(context()).setGroupNameAndPhoto("r1", "Us", photo.getPath(), IGNORE);
        mServer.assertSent("PUT", "/rooms/r1/", "{\"name\":\"Us\",\"image\":\"AQID\"}");
    }

    @Test
    public void groupPhoto_thatCantBeRead_isLeftOut() throws Exception {
        new LSDKChat(context()).setGroupNameAndPhoto("r1", "Us", "/no/such/photo.jpg", IGNORE);
        mServer.assertSent("PUT", "/rooms/r1/", "{\"name\":\"Us\"}");
    }
}
