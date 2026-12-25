package jp.co.cyberagent.stf.util;

import static org.junit.Assert.assertEquals;

import android.view.MotionEvent;

import org.junit.Test;

public class TouchContactsTest {
    private final StringBuilder events = new StringBuilder();
    private final TouchContacts contacts = new TouchContacts(3, this::record);

    // Writes an event as its action, the index of its pointer if it has one and the
    // id@x,y of every pointer
    private void record(int action, TouchContacts.Contact[] pointers, int count) {
        int index = action >> MotionEvent.ACTION_POINTER_INDEX_SHIFT;
        switch (action & MotionEvent.ACTION_MASK) {
            case MotionEvent.ACTION_DOWN:
                events.append("DOWN");
                break;
            case MotionEvent.ACTION_UP:
                events.append("UP");
                break;
            case MotionEvent.ACTION_MOVE:
                events.append("MOVE");
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                events.append("POINTER_DOWN#").append(index);
                break;
            case MotionEvent.ACTION_POINTER_UP:
                events.append("POINTER_UP#").append(index);
                break;
            default:
                events.append("unexpected ").append(action);
        }
        for (int i = 0; i < count; i++) {
            events.append(' ').append(pointers[i].id)
                .append('@').append(pointers[i].x).append(',').append(pointers[i].y);
        }
        events.append('\n');
    }

    private void assertEvents(String... expected) {
        StringBuilder lines = new StringBuilder();
        for (String line : expected) {
            lines.append(line).append('\n');
        }
        assertEquals(lines.toString(), events.toString());
        events.setLength(0);
    }

    private void press(int... ids) {
        for (int id : ids) {
            contacts.down(id, id, id);
        }
        contacts.commit();
        events.setLength(0);
    }

    @Test
    public void reportsOneFinger() {
        contacts.down(0, 1, 2);
        contacts.commit();
        contacts.move(0, 3, 4);
        contacts.commit();
        contacts.up(0);
        contacts.commit();

        assertEvents("DOWN 0@1,2", "MOVE 0@3,4", "UP 0@3,4");
    }

    @Test
    public void reportsFingersThatChangeInTheirOwnCommits() {
        contacts.down(0, 1, 1);
        contacts.commit();
        contacts.down(1, 5, 5);
        contacts.commit();
        contacts.move(1, 6, 6);
        contacts.commit();
        contacts.up(1);
        contacts.commit();
        contacts.up(0);
        contacts.commit();

        assertEvents("DOWN 0@1,1", "POINTER_DOWN#1 0@1,1 1@5,5", "MOVE 0@1,1 1@6,6",
            "POINTER_UP#1 0@1,1 1@6,6", "UP 0@1,1");
    }

    @Test
    public void reportsFingersThatChangeInTheSameCommits() {
        contacts.down(0, 1, 1);
        contacts.down(1, 5, 5);
        contacts.commit();
        contacts.move(0, 2, 2);
        contacts.move(1, 4, 4);
        contacts.commit();
        contacts.up(0);
        contacts.up(1);
        contacts.commit();

        assertEvents("DOWN 0@1,1", "POINTER_DOWN#1 0@1,1 1@5,5", "MOVE 0@2,2 1@4,4",
            "POINTER_UP#0 0@2,2 1@4,4", "UP 1@4,4");
    }

    @Test
    public void usesThePointerIndexInsteadOfTheContact() {
        contacts.down(2, 2, 2);
        contacts.commit();
        contacts.down(1, 1, 1);
        contacts.commit();
        contacts.up(2);
        contacts.commit();
        contacts.up(1);
        contacts.commit();

        assertEvents("DOWN 2@2,2", "POINTER_DOWN#0 1@1,1 2@2,2", "POINTER_UP#1 1@1,1 2@2,2",
            "UP 1@1,1");
    }

    @Test
    public void reportsLiftsThenMovesThenNewFingers() {
        press(0, 1);

        contacts.down(2, 2, 2);
        contacts.move(1, 7, 7);
        contacts.up(0);
        contacts.commit();

        assertEvents("POINTER_UP#0 0@0,0 1@7,7", "MOVE 1@7,7", "POINTER_DOWN#1 1@7,7 2@2,2");
    }

    @Test
    public void ignoresContactsThatAreNotDown() {
        contacts.up(0);
        contacts.move(1, 5, 5);
        contacts.commit();
        assertEvents();

        contacts.down(1, 1, 1);
        contacts.commit();
        contacts.up(0);
        contacts.commit();
        assertEvents("DOWN 1@1,1");
    }

    @Test
    public void dropsAFingerThatIsLiftedBeforeItsCommit() {
        contacts.down(0, 1, 1);
        contacts.up(0);
        contacts.commit();

        assertEvents();
    }

    @Test
    public void liftsEverythingWhenAFingerThatIsDownGoesDownAgain() {
        press(0, 1);

        contacts.down(0, 9, 9);
        contacts.commit();

        assertEvents("POINTER_UP#0 0@0,0 1@1,1", "UP 1@1,1", "DOWN 0@9,9");
    }

    @Test
    public void reportsALiftAndANewDownOfTheSameCommit() {
        press(0);

        contacts.up(0);
        contacts.down(0, 9, 9);
        contacts.commit();

        assertEvents("UP 0@0,0", "DOWN 0@9,9");
    }

    @Test
    public void resetLiftsEverythingAndForgetsTheRest() {
        press(0, 1);

        contacts.down(2, 2, 2);
        contacts.move(1, 7, 7);
        contacts.reset();
        contacts.commit();

        assertEvents("POINTER_UP#0 0@0,0 1@7,7", "UP 1@7,7");
    }
}
