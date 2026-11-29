package com.feima.btp.util;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

@OnlyIn(Dist.CLIENT)
public final class InputHelper {

    private InputHelper() {}

    public static boolean isPhysicalRightPressed() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return false;
        long window = mc.getWindow().getWindow();
        if (window == 0L) return false;
        return GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
    }
}