package jp.co.cyberagent.stf.util;

import android.view.MotionEvent;

/**
 * Keeps track of the contacts a minitouch client puts down and turns its commits into the pointer
 * actions Android expects. Commands that make no sense, such as lifting a contact that is not
 * down, are handled the way minitouch handles them.
 */
public class TouchContacts {
    public interface Listener {
        /**
         * @param action a MotionEvent action, with the pointer index where it needs one
         * @param pointers the contacts of the event in ascending order, valid during the call only
         * @param count how many of the pointers are used
         */
        void onTouch(int action, Contact[] pointers, int count);
    }

    public static class Contact {
        public final int id;
        public int x;
        public int y;
        // Down as far as the client is concerned
        private boolean down;
        // Down as far as Android is concerned, which only changes on a commit
        private boolean reported;
        private boolean moved;

        private Contact(int id) {
            this.id = id;
        }
    }

    private final Contact[] contacts;
    private final Contact[] pointers;
    private final Listener listener;

    public TouchContacts(int maxContacts, Listener listener) {
        this.listener = listener;
        contacts = new Contact[maxContacts];
        pointers = new Contact[maxContacts];
        for (int i = 0; i < maxContacts; i++) {
            contacts[i] = new Contact(i);
        }
    }

    public void down(int id, int x, int y) {
        Contact contact = contacts[id];
        if (contact.down) {
            reset();
        } else if (contact.reported) {
            // Lifted and put down again before a commit: Android has to see the lift first
            commit();
        }
        contact.down = true;
        contact.x = x;
        contact.y = y;
    }

    public void move(int id, int x, int y) {
        Contact contact = contacts[id];
        if (contact.down) {
            contact.moved = true;
            contact.x = x;
            contact.y = y;
        }
    }

    public void up(int id) {
        contacts[id].down = false;
    }

    /**
     * Reports the changes since the last commit in the order Android itself uses for a touch
     * screen: lifted pointers, one move for all the others, new pointers.
     */
    public void commit() {
        for (Contact contact : contacts) {
            if (contact.reported && !contact.down) {
                report(MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, contact);
                contact.reported = false;
            }
        }

        boolean moved = false;
        for (Contact contact : contacts) {
            moved |= contact.reported && contact.moved;
            contact.moved = false;
        }
        if (moved) {
            listener.onTouch(MotionEvent.ACTION_MOVE, pointers, collectPointers());
        }

        for (Contact contact : contacts) {
            if (contact.down && !contact.reported) {
                contact.reported = true;
                report(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, contact);
            }
        }
    }

    /**
     * Lifts everything that is down and forgets what was not committed.
     */
    public void reset() {
        for (Contact contact : contacts) {
            contact.down = false;
        }
        commit();
    }

    private void report(int onlyPointerAction, int pointerAction, Contact changed) {
        int count = collectPointers();
        int action = onlyPointerAction;
        if (count > 1) {
            int index = 0;
            while (pointers[index] != changed) {
                index++;
            }
            action = pointerAction | (index << MotionEvent.ACTION_POINTER_INDEX_SHIFT);
        }
        listener.onTouch(action, pointers, count);
    }

    private int collectPointers() {
        int count = 0;
        for (Contact contact : contacts) {
            if (contact.reported) {
                pointers[count++] = contact;
            }
        }
        return count;
    }
}
