package com.putzwirk.item_hotkeys;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class KeyLabels {

    private static final int SHIFT_OFFSET = 10000;

    private KeyLabels() {
    }

    public static boolean isBindable(int keyCode) {
        if (keyCode >= GLFW.GLFW_KEY_A && keyCode <= GLFW.GLFW_KEY_Z) {
            return true;
        }
        if (keyCode >= GLFW.GLFW_KEY_0 && keyCode <= GLFW.GLFW_KEY_9) {
            return true;
        }
        if (keyCode >= GLFW.GLFW_KEY_F1 && keyCode <= GLFW.GLFW_KEY_F12) {
            return true;
        }
        if (keyCode >= GLFW.GLFW_KEY_KP_0 && keyCode <= GLFW.GLFW_KEY_KP_9) {
            return true;
        }
        return keyCode == GLFW.GLFW_KEY_PERIOD
                || keyCode == GLFW.GLFW_KEY_COMMA
                || keyCode == GLFW.GLFW_KEY_SLASH
                || keyCode == GLFW.GLFW_KEY_SEMICOLON
                || keyCode == GLFW.GLFW_KEY_APOSTROPHE;
    }

    public static boolean isBindableMouseButton(int button) {
        return button >= GLFW.GLFW_MOUSE_BUTTON_3 && button <= GLFW.GLFW_MOUSE_BUTTON_8;
    }

    public static boolean isBindableCode(int stored) {
        boolean shift = needsShift(stored);
        int code = baseCode(stored);
        if (isMouseCode(code)) {
            return isBindableMouseButton(mouseButton(code));
        }
        if (isPlainDigit(code)) {
            return shift;
        }
        return isBindable(code);
    }

    public static int withShift(int code) {
        return code >= 0 ? code + SHIFT_OFFSET : code - SHIFT_OFFSET;
    }

    public static int baseCode(int stored) {
        if (stored >= SHIFT_OFFSET) {
            return stored - SHIFT_OFFSET;
        }
        if (stored <= -SHIFT_OFFSET) {
            return stored + SHIFT_OFFSET;
        }
        return stored;
    }

    public static boolean needsShift(int stored) {
        return stored >= SHIFT_OFFSET || stored <= -SHIFT_OFFSET;
    }

    public static int mouseCode(int button) {
        return -1 - button;
    }

    public static boolean isMouseCode(int code) {
        return code < 0;
    }

    public static int mouseButton(int code) {
        return -1 - code;
    }

    public static boolean isPlainDigit(int code) {
        return code >= GLFW.GLFW_KEY_0 && code <= GLFW.GLFW_KEY_9;
    }

    public static boolean requiresShift(Minecraft mc, int baseCode) {
        if (!isMouseCode(baseCode) && isPlainDigit(baseCode)) {
            return true;
        }
        if (matchesCode(mc.options.keyInventory, baseCode)) {
            return true;
        }
        for (KeyMapping mapping : mc.options.keyMappings) {
            if (mapping == null || mapping.isUnbound()) {
                continue;
            }
            if (!KeyMapping.CATEGORY_MOVEMENT.equals(mapping.getCategory())) {
                continue;
            }
            if (matchesCode(mapping, baseCode)) {
                return true;
            }
        }
        return false;
    }

    public static int bindingCode(Minecraft mc, int baseCode) {
        return requiresShift(mc, baseCode) ? withShift(baseCode) : baseCode;
    }

    public static String label(int stored) {
        boolean shift = needsShift(stored);
        int code = baseCode(stored);
        String base;
        if (isMouseCode(code)) {
            int button = mouseButton(code);
            base = button == GLFW.GLFW_MOUSE_BUTTON_3 ? "MMB" : "M" + (button + 1);
        } else if (code >= GLFW.GLFW_KEY_F1 && code <= GLFW.GLFW_KEY_F12) {
            base = "F" + (code - GLFW.GLFW_KEY_F1 + 1);
        } else if (code >= GLFW.GLFW_KEY_KP_0 && code <= GLFW.GLFW_KEY_KP_9) {
            base = "Num" + (code - GLFW.GLFW_KEY_KP_0);
        } else if (code == GLFW.GLFW_KEY_PERIOD) {
            base = ".";
        } else if (code == GLFW.GLFW_KEY_COMMA) {
            base = ",";
        } else if (code == GLFW.GLFW_KEY_SLASH) {
            base = "/";
        } else if (code == GLFW.GLFW_KEY_SEMICOLON) {
            base = ":";
        } else if (code == GLFW.GLFW_KEY_APOSTROPHE) {
            base = "'";
        } else if (code >= GLFW.GLFW_KEY_A && code <= GLFW.GLFW_KEY_Z) {
            base = String.valueOf((char) ('A' + code - GLFW.GLFW_KEY_A));
        } else if (code >= GLFW.GLFW_KEY_0 && code <= GLFW.GLFW_KEY_9) {
            base = String.valueOf((char) ('0' + code - GLFW.GLFW_KEY_0));
        } else {
            base = String.valueOf(code);
        }
        return shift ? "Shift+" + base : base;
    }

    private static boolean matchesCode(KeyMapping mapping, int baseCode) {
        if (mapping == null || mapping.isUnbound()) {
            return false;
        }
        return isMouseCode(baseCode) ? mapping.matchesMouse(mouseButton(baseCode)) : mapping.matches(baseCode, 0);
    }
}
