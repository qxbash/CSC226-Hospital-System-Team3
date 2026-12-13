package medical_action_tracking;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LinkedQueueTest {
    @Test
    void emptyQueueHasNoFrontOrItems() {
        LinkedQueue<String> queue = new LinkedQueue<>();

        assertTrue(queue.isEmpty());
        assertEquals(0, queue.size());
        assertNull(queue.peekFront());
        assertNull(queue.dequeue());
        assertEquals("[]", queue.toString());
    }

    @Test
    void queueRemovesItemsInFifoOrderAndResetsAfterLastItem() {
        LinkedQueue<String> queue = new LinkedQueue<>();
        queue.enqueue("first");
        queue.enqueue("second");

        assertEquals("first", queue.peekFront());
        assertEquals("first", queue.dequeue());
        assertEquals("second", queue.dequeue());
        assertTrue(queue.isEmpty());
        assertEquals(0, queue.size());
        assertNull(queue.peekFront());
    }

    @Test
    void recursiveDisplayIsFrontToRearAndDoesNotRemoveItems() {
        LinkedQueue<String> queue = new LinkedQueue<>();
        queue.enqueue("alpha");
        queue.enqueue("beta");

        assertEquals("[alpha, beta]", queue.toString());
        assertEquals(2, queue.size());
        assertEquals("alpha", queue.dequeue());
    }

    @Test
    void rejectsNullItems() {
        LinkedQueue<String> queue = new LinkedQueue<>();

        assertThrows(IllegalArgumentException.class, () -> queue.enqueue(null));
    }
    @Test
    void removeTakesOutFrontMiddleAndRearAndKeepsQueueWorking() {
        LinkedQueue<String> queue = new LinkedQueue<>();
        queue.enqueue("A");
        queue.enqueue("B");
        queue.enqueue("C");
        queue.enqueue("D");

        // middle
        assertTrue(queue.remove("B"));
        assertEquals(java.util.List.of("A", "C", "D"), queue.toList());
        // rear, then enqueue still adds to the end
        assertTrue(queue.remove("D"));
        queue.enqueue("E");
        assertEquals(java.util.List.of("A", "C", "E"), queue.toList());
        // front
        assertTrue(queue.remove("A"));
        assertEquals("C", queue.peekFront());
        // missing item changes nothing
        assertFalse(queue.remove("Z"));
        assertEquals(2, queue.size());
        // remove everything, then the queue still works
        assertTrue(queue.remove("C"));
        assertTrue(queue.remove("E"));
        assertTrue(queue.isEmpty());
        queue.enqueue("F");
        assertEquals("F", queue.peekFront());
        assertEquals(1, queue.size());
    }
}
