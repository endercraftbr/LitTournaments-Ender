package me.waterarchery.littournaments.utils;

import java.util.List;

public final class MenuLore {

    private MenuLore() {
    }

    public static List<String> orEmpty(List<String> lore) {
        return lore == null ? List.of() : lore;
    }
}
