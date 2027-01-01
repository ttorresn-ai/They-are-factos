package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SyncGateTest {
    @Test
    void gateSendsFirstValueAndOnlyChanges() {
        SyncGate<String> gate = new SyncGate<>();
        assertTrue(gate.shouldSend("a"));
        assertTrue(gate.hasValue());
        assertFalse(gate.shouldSend("a"));
        assertTrue(gate.shouldSend("b"));
        assertFalse(gate.shouldSend("b"));
    }

    @Test
    void gateInvalidateForcesResendAndNullIsAValue() {
        SyncGate<String> gate = new SyncGate<>();
        assertTrue(gate.shouldSend(null));
        assertFalse(gate.shouldSend(null));
        gate.invalidate();
        assertFalse(gate.hasValue());
        assertTrue(gate.shouldSend(null));
        assertTrue(gate.shouldSend("x"));
        gate.invalidate();
        assertTrue(gate.shouldSend("x"));
    }

    @Test
    void gateUsesLogicalEquality() {
        SyncGate<List<Integer>> gate = new SyncGate<>();
        assertTrue(gate.shouldSend(List.of(1, 2, 3)));
        assertFalse(gate.shouldSend(new ArrayList<>(List.of(1, 2, 3))));
        assertTrue(gate.shouldSend(List.of(1, 2, 4)));
    }

    @Test
    void audienceDetectsJoinAndLeave() {
        SyncGate.Audience audience = new SyncGate.Audience();
        UUID a = new UUID(1, 1), b = new UUID(2, 2);
        assertTrue(audience.update(List.of(a)));
        assertEquals(1, audience.size());
        assertFalse(audience.update(List.of(a)));
        assertTrue(audience.update(List.of(a, b)));
        assertFalse(audience.update(List.of(b, a)));
        assertTrue(audience.update(List.of(b)));
        assertTrue(audience.update(List.of(a)));
        assertTrue(audience.update(List.of()));
        assertEquals(0, audience.size());
    }

    @Test
    void audienceEmptyStaysEmptyUntilPlayerAppears() {
        SyncGate.Audience audience = new SyncGate.Audience();
        assertFalse(audience.update(List.of()));
        UUID a = new UUID(3, 3);
        assertTrue(audience.update(List.of(a)));
        assertFalse(audience.update(List.of(a)));
    }

    @Test
    void perPlayerOnlySendsChangesAndForgetsDepartedPlayers() {
        SyncGate.PerPlayer<List<String>> sent = new SyncGate.PerPlayer<>();
        UUID a = new UUID(4, 4), b = new UUID(5, 5);
        assertTrue(sent.shouldSend(a, List.of("u1")));
        assertFalse(sent.shouldSend(a, new ArrayList<>(List.of("u1"))));
        assertTrue(sent.shouldSend(b, List.of("u2")));
        assertFalse(sent.shouldSend(b, List.of("u2")));
        assertTrue(sent.shouldSend(a, List.of("u1", "u3")));
        assertEquals(2, sent.size());
        sent.retain(List.of(a));
        assertEquals(1, sent.size());
        // b volvió: hay que reenviarle su estado aunque sea el mismo.
        assertTrue(sent.shouldSend(b, List.of("u2")));
        // a no se fue: sigue sin cambios.
        assertFalse(sent.shouldSend(a, List.of("u1", "u3")));
        sent.clear();
        assertEquals(0, sent.size());
        assertTrue(sent.shouldSend(a, List.of("u1", "u3")));
    }

    @Test
    void perPlayerForgetResendsSameStateAfterRelog() {
        SyncGate.PerPlayer<List<String>> sent = new SyncGate.PerPlayer<>();
        UUID a = new UUID(6, 6), b = new UUID(7, 7);
        assertTrue(sent.shouldSend(a, List.of("u1")));
        assertTrue(sent.shouldSend(b, List.of("u2")));
        sent.forget(a);
        assertTrue(sent.shouldSend(a, List.of("u1")));
        assertFalse(sent.shouldSend(b, List.of("u2")));
    }

    @Test
    void sameCellsComparesContentNotReferences() {
        List<int[]> a = List.of(new int[] {1, 2}, new int[] {-3, 4, 5});
        List<int[]> b = List.of(new int[] {1, 2}, new int[] {-3, 4, 5});
        List<int[]> c = List.of(new int[] {1, 2}, new int[] {-3, 4, 6});
        assertTrue(SyncGate.sameCells(a, b));
        assertEquals(SyncGate.cellsHash(a), SyncGate.cellsHash(b));
        assertFalse(SyncGate.sameCells(a, c));
        assertNotEquals(SyncGate.cellsHash(a), SyncGate.cellsHash(c));
        assertFalse(SyncGate.sameCells(a, List.of(new int[] {1, 2})));
        assertTrue(SyncGate.sameCells(List.of(), List.of()));
        assertFalse(SyncGate.sameCells(null, List.of()));
        assertEquals(0, SyncGate.cellsHash(null));
    }
}
