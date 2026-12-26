package com.linute.linute.MainContent.EventBuses;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import io.reactivex.rxjava3.observers.TestObserver;

/** The two buses that tell the screens about new messages and notifications. */
public class EventBusesTest {

    @Test
    public void aNotificationReachesEveryoneListening() {
        NotificationEventBus bus = NotificationEventBus.getInstance();
        TestObserver<NotificationEvent> first = bus.getObservable().test();
        TestObserver<NotificationEvent> second = bus.getObservable().test();
        NotificationEvent event = new NotificationEvent(NotificationEvent.DISCOVER, true);

        bus.setNotification(event);

        first.assertValue(event).assertNotComplete();
        second.assertValue(event);
        first.dispose();
        second.dispose();
    }

    @Test
    public void aNotificationIsNotKeptForLater() {
        NotificationEventBus bus = NotificationEventBus.getInstance();
        TestObserver<NotificationEvent> stopped = bus.getObservable().test();
        stopped.dispose();

        bus.setNotification(new NotificationEvent(NotificationEvent.ACTIVITY, true));

        stopped.assertNoValues();
        TestObserver<NotificationEvent> late = bus.getObservable().test();
        late.assertNoValues();
        late.dispose();
    }

    @Test
    public void aMessageReachesOnlyThoseListening() {
        NewMessageBus bus = NewMessageBus.getInstance();
        TestObserver<NewMessageEvent> listening = bus.getObservable().test();
        NewMessageEvent event = new NewMessageEvent(true);

        bus.setNewMessage(event);

        listening.assertValue(event).assertNotComplete();
        listening.dispose();
        TestObserver<NewMessageEvent> late = bus.getObservable().test();
        late.assertNoValues();
        late.dispose();
    }

    @Test
    public void thereIsOneBusOfEachKind() {
        assertNotNull(NotificationEventBus.getInstance());
        assertSame(NotificationEventBus.getInstance(), NotificationEventBus.getInstance());
        assertNotNull(NewMessageBus.getInstance());
        assertSame(NewMessageBus.getInstance(), NewMessageBus.getInstance());
    }

    @Test
    public void notificationKeepsItsValues() {
        assertEquals(0, NotificationEvent.ACTIVITY);
        assertEquals(1, NotificationEvent.DISCOVER);

        NotificationEvent event = new NotificationEvent(NotificationEvent.DISCOVER, false);
        assertEquals(NotificationEvent.DISCOVER, event.getType());
        assertFalse(event.hasNotification());
        assertTrue(new NotificationEvent(NotificationEvent.ACTIVITY, true).hasNotification());
    }

    /** The room and the text are only set when a message arrives while the app is open. */
    @Test
    public void messageStartsWithoutRoomAndText() {
        NewMessageEvent event = new NewMessageEvent(false);
        assertFalse(event.hasNewMessage());
        assertNull(event.getRoomId());
        assertNull(event.getMessage());

        event.setRoomId("room");
        event.setMessage("hi");
        assertEquals("room", event.getRoomId());
        assertEquals("hi", event.getMessage());

        event.setRoomId(null);
        event.setMessage(null);
        assertNull(event.getRoomId());
        assertNull(event.getMessage());
        assertTrue(new NewMessageEvent(true).hasNewMessage());
    }
}
