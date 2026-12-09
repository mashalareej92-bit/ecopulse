package com.ecopulse.app.ui.alerts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.network.dto.AlertDto;
import com.google.gson.Gson;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import org.junit.Test;

/** Plain JVM test: which alert rows are unread, and the optimistic mark-as-read with its undo. */
public class AlertReadTrackerTest {

    private static AlertDto alert(long id, boolean read) {
        return new Gson().fromJson("{\"id\":" + id + ",\"read\":" + read + "}", AlertDto.class);
    }

    private static final AlertDto UNREAD_1 = alert(1, false);
    private static final AlertDto UNREAD_2 = alert(2, false);
    private static final AlertDto READ_3 = alert(3, true);
    private static final List<AlertDto> LIST = Arrays.asList(UNREAD_1, UNREAD_2, READ_3);

    @Test
    public void rowIsUnread_onlyIfNeitherTheServerNorTheScreenHasItRead() {
        AlertReadTracker tracker = new AlertReadTracker();
        assertTrue(tracker.isUnread(UNREAD_1));
        assertFalse(tracker.isUnread(READ_3));

        tracker.markRead(UNREAD_1);
        assertFalse(tracker.isUnread(UNREAD_1));
        assertTrue(AlertReadTracker.isUnread(UNREAD_2, Collections.singleton(1L)));
        assertFalse(AlertReadTracker.isUnread(UNREAD_1, Collections.singleton(1L)));
    }

    @Test
    public void markRead_needsACall_onlyTheFirstTime() {
        AlertReadTracker tracker = new AlertReadTracker();
        assertTrue(tracker.markRead(UNREAD_1));
        assertFalse("tapping it again", tracker.markRead(UNREAD_1));
        assertFalse("already read on the server", tracker.markRead(READ_3));
    }

    @Test
    public void aFailedCall_putsTheRowBackToUnread() {
        AlertReadTracker tracker = new AlertReadTracker();
        tracker.markRead(UNREAD_1);

        tracker.revert(Collections.singletonList(1L));

        assertTrue(tracker.isUnread(UNREAD_1));
        assertTrue(tracker.snapshot().isEmpty());
        assertTrue("and a retry works", tracker.markRead(UNREAD_1));
    }

    @Test
    public void markAll_marksOnlyTheUnreadOnes_andReturnsThem() {
        AlertReadTracker tracker = new AlertReadTracker();

        assertEquals(Arrays.asList(1L, 2L), tracker.markAllRead(LIST));

        assertEquals(0, tracker.unreadCount(LIST));
        assertEquals(new HashSet<>(Arrays.asList(1L, 2L)), tracker.snapshot());
        assertTrue("nothing left to mark", tracker.markAllRead(LIST).isEmpty());
        assertTrue(tracker.markAllRead(null).isEmpty());
    }

    @Test
    public void markAllThatFails_revertsOnlyWhatItMarked() {
        AlertReadTracker tracker = new AlertReadTracker();
        tracker.markRead(UNREAD_1);                      // marked earlier, confirmed
        List<Long> marked = tracker.markAllRead(LIST);   // adds 2

        tracker.revert(marked);

        assertFalse(tracker.isUnread(UNREAD_1));
        assertTrue(tracker.isUnread(UNREAD_2));
        assertEquals(1, tracker.unreadCount(LIST));
    }

    @Test
    public void unreadCount_followsTheListAndTheMarkings() {
        AlertReadTracker tracker = new AlertReadTracker();
        assertEquals(2, tracker.unreadCount(LIST));
        assertEquals(0, tracker.unreadCount(Collections.<AlertDto>emptyList()));
        assertEquals(0, tracker.unreadCount(null));

        tracker.markRead(UNREAD_2);
        assertEquals(1, tracker.unreadCount(LIST));
    }

    @Test
    public void aReloadForgetsWhatTheServerNowReportsAsRead_butKeepsTheRest() {
        AlertReadTracker tracker = new AlertReadTracker();
        tracker.markAllRead(LIST);

        // The server confirmed alert 1 but still lists alert 2 as unread (its call has not landed yet).
        tracker.sync(Arrays.asList(alert(1, true), alert(2, false), READ_3));

        assertEquals(Collections.singleton(2L), tracker.snapshot());
        assertFalse(tracker.isUnread(alert(2, false)));
    }

    @Test
    public void snapshot_isACopy() {
        AlertReadTracker tracker = new AlertReadTracker();
        tracker.markRead(UNREAD_1);
        java.util.Set<Long> before = tracker.snapshot();

        tracker.markRead(UNREAD_2);

        assertEquals(Collections.singleton(1L), before);
    }
}
