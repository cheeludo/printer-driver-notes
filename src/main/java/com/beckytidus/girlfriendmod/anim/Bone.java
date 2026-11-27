package com.beckytidus.girlfriendmod.anim;

import java.util.Locale;

/** The parts of the player-shaped model an animation can move. ROOT moves the whole body. */
public enum Bone {
    HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG, ROOT;

    public static final int COUNT = values().length;

    public static Bone parse(String name) {
        String n = name.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return switch (n) {
            case "head" -> HEAD;
            case "body", "torso", "chest" -> BODY;
            case "right_arm", "rightarm", "arm_right" -> RIGHT_ARM;
            case "left_arm", "leftarm", "arm_left" -> LEFT_ARM;
            case "right_leg", "rightleg", "leg_right" -> RIGHT_LEG;
            case "left_leg", "leftleg", "leg_left" -> LEFT_LEG;
            case "root", "whole_body", "all" -> ROOT;
            default -> null;
        };
    }
}
