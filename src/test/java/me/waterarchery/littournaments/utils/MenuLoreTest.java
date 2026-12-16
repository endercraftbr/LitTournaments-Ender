package me.waterarchery.littournaments.utils;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuLoreTest {

    @Test
    void nullLoreBecomesEmptyList() {
        List<String> lore = MenuLore.orEmpty(null);

        assertNotNull(lore);
        assertTrue(lore.isEmpty());
    }

    @Test
    void existingLoreIsPreserved() {
        List<String> original = List.of("line");

        assertSame(original, MenuLore.orEmpty(original));
        assertEquals(List.of("line"), MenuLore.orEmpty(original));
    }
}
