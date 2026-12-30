package com.linute.linute.MainContent.Uploading;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import okio.Buffer;
import okio.BufferedSink;
import okio.Okio;
import okio.Sink;

/** The upload that says how far it is. */
public class CountingRequestBodyTest {

    private final List<String> mProgress = new ArrayList<>();
    private final Buffer mSent = new Buffer();
    /** Holds what it gets until it is told to send it. */
    private final BufferedSink mConnection = Okio.buffer((Sink) mSent);

    private CountingRequestBody send(String json) throws IOException {
        CountingRequestBody body = new CountingRequestBody(json, (sent, all) -> {
            mProgress.add(sent + "/" + all);
            // What was counted is on its way already
            assertEquals(sent, mSent.size());
        });
        body.writeTo(mConnection);
        return body;
    }

    @Test
    public void countsEvery2048Bytes() throws IOException {
        String json = "a".repeat(5000);
        CountingRequestBody body = send(json);
        assertEquals(json, mSent.readUtf8());
        assertEquals(List.of("2048/5000", "4096/5000", "5000/5000"), mProgress);
        assertEquals("application/json; charset=utf-8", String.valueOf(body.contentType()));
        assertEquals(5000, body.contentLength());
    }

    @Test
    public void countsBytesAndNotLetters() throws IOException {
        String json = "{\"title\":\"\u00e9\uD83D\uDE00\"}";
        int bytes = json.getBytes(StandardCharsets.UTF_8).length;
        assertEquals(bytes, send(json).contentLength());
        assertEquals(json, mSent.readUtf8());
        assertEquals(List.of(bytes + "/" + bytes), mProgress);
    }

    /** OkHttp sends it again when a connection was lost before the server had read anything. */
    @Test
    public void canBeSentTwice() throws IOException {
        CountingRequestBody body = send("{}");
        mSent.clear();
        body.writeTo(mConnection);
        assertEquals("{}", mSent.readUtf8());
        assertEquals(List.of("2/2", "2/2"), mProgress);
    }

    @Test
    public void nothingToSend() throws IOException {
        assertEquals(0, send("").contentLength());
        assertEquals(List.of(), mProgress);
    }
}
