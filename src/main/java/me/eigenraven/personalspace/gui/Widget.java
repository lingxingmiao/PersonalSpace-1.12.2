package me.eigenraven.personalspace.gui;

import java.awt.Rectangle;
import java.util.ArrayList;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.init.SoundEvents;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.lwjgl.opengl.GL11;

import com.google.common.collect.Lists;

@SideOnly(Side.CLIENT)
public class Widget {

    public Rectangle position = new Rectangle(0, 0, 1, 1);
    public boolean visible = true, enabled = true;
    public ArrayList<Widget> children = Lists.newArrayList();
    protected boolean dragged = false;

    public final void addChild(Widget w) {
        if (w != null) {
            children.add(w);
        }
    }

    public final void update() {
        this.updateImpl();
        for (Widget w : children) {
            w.update();
        }
    }

    protected void updateImpl() {}

    public final boolean testPoint(int x, int y) {
        return visible && x >= position.x && y >= position.y && x < position.getMaxX() && y < position.getMaxY();
    }

    /** Absolute GUI-space position of this widget, accumulated during {@link #draw}. */
    protected int absX = 0, absY = 0;
    /** Screen-space origin/scroll of the host GUI, needed to clamp tooltips correctly. */
    private static int hostGuiLeft = 0, hostGuiTop = 0, hostScrollY = 0;

    /** Called by the host screen once per frame so tooltips can convert content space into screen space. */
    public static void setTooltipContext(int guiLeft, int guiTop, int scrollY) {
        hostGuiLeft = guiLeft;
        hostGuiTop = guiTop;
        hostScrollY = scrollY;
    }

    public final void draw(int mouseX, int mouseY, float partialTicks) {
        GlStateManager.translate(position.x, position.y, 0);
        if (visible) {
            drawImpl(mouseX, mouseY, partialTicks);
            for (Widget w : children) {
                w.draw(mouseX - position.x, mouseY - position.y, partialTicks);
            }
        }
        GlStateManager.translate(-position.x, -position.y, 0);
    }

    /**
     * Recursively records each widget's absolute GUI position. Runs before drawing so widgets whose popups are drawn
     * as an overlay (the block dropdown) know where they actually are, even when the host page scrolls.
     */
    public final void updateAbsolutePositions(int parentX, int parentY) {
        this.absX = parentX + position.x;
        this.absY = parentY + position.y;
        for (Widget w : children) {
            w.updateAbsolutePositions(this.absX, this.absY);
        }
    }

    public int getAbsX() {
        return absX;
    }

    public int getAbsY() {
        return absY;
    }

    protected void drawImpl(int mouseX, int mouseY, float partialTicks) {}

    public final void drawForeground(int mouseX, int mouseY, float partialTicks) {
        GlStateManager.translate(position.x, position.y, 0);
        if (visible) {
            drawForegroundImpl(mouseX, mouseY, partialTicks);
            for (Widget w : children) {
                w.drawForeground(mouseX - position.x, mouseY - position.y, partialTicks);
            }
        }
        GlStateManager.translate(-position.x, -position.y, 0);
    }

    /** Absolute content-space position of this widget during the current foreground pass. */
    private int fgAbsX = 0, fgAbsY = 0;

    /**
     * Foreground pass that also carries the absolute position, so tooltips anchor to the widget that is actually
     * hovered even when it lives inside a nested container.
     */
    public final void drawForegroundAt(int mouseX, int mouseY, float partialTicks, int parentX, int parentY) {
        this.fgAbsX = parentX + position.x;
        this.fgAbsY = parentY + position.y;
        GlStateManager.translate(position.x, position.y, 0);
        if (visible) {
            drawForegroundImpl(mouseX, mouseY, partialTicks);
            for (Widget w : children) {
                w.drawForegroundAt(mouseX - position.x, mouseY - position.y, partialTicks, this.fgAbsX, this.fgAbsY);
            }
        }
        GlStateManager.translate(-position.x, -position.y, 0);
    }

    protected void drawForegroundImpl(int mouseX, int mouseY, float partialTicks) {}

    public final boolean keyTyped(char character, int key) {
        if (!visible) return false;
        if (this.keyTypedImpl(character, key)) {
            return true;
        }
        for (Widget w : children) {
            if (w.keyTyped(character, key)) {
                return true;
            }
        }
        return false;
    }

    protected boolean keyTypedImpl(char character, int key) {
        return false;
    }

    public final boolean mouseClicked(int x, int y, int button) {
        if (!visible) return false;
        if (enabled && this.testPoint(x, y) && this.mouseClickedImpl(x, y, button)) {
            dragged = true;
            return true;
        } else if (enabled && !this.testPoint(x, y)) {
            mouseClickedOutsideImpl(x, y, button);
        }
        for (Widget w : children) {
            if (w.mouseClicked(x - position.x, y - position.y, button)) {
                return true;
            }
        }
        return false;
    }

    protected boolean mouseClickedImpl(int x, int y, int button) {
        return false;
    }

    protected void mouseClickedOutsideImpl(int x, int y, int button) {}

    public final boolean mouseMovedOrUp(int x, int y, int button) {
        if (!visible) return false;
        dragged = false;
        if (enabled && this.testPoint(x, y) && this.mouseMovedOrUpImpl(x, y, button)) {
            return true;
        }
        for (Widget w : children) {
            if (w.mouseMovedOrUp(x - position.x, y - position.y, button)) {
                return true;
            }
        }
        return false;
    }

    protected boolean mouseMovedOrUpImpl(int x, int y, int button) {
        return false;
    }

    public final boolean mouseClickMove(int x, int y, int lastBtn, long timeDragged) {
        if (!visible) return false;
        if (((enabled && this.testPoint(x, y)) || dragged) && this.mouseClickMoveImpl(x, y, lastBtn, timeDragged)) {
            return true;
        }
        for (Widget w : children) {
            if (w.mouseClickMove(x - position.x, y - position.y, lastBtn, timeDragged)) {
                return true;
            }
        }
        return false;
    }

    protected boolean mouseClickMoveImpl(int x, int y, int lastBtn, long timeDragged) {
        return false;
    }

    public final void clickSound() {
        Minecraft.getMinecraft().getSoundHandler()
                .playSound(
                        PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    public static void drawGradientRect(int xLeft, int yTop, int xRight, int yBottom, int topRGBA, int bottomRGBA,
            int zLevel) {
        float topA = (float) (topRGBA >> 24 & 255) / 255.0F;
        float topR = (float) (topRGBA >> 16 & 255) / 255.0F;
        float topG = (float) (topRGBA >> 8 & 255) / 255.0F;
        float topB = (float) (topRGBA & 255) / 255.0F;
        float bottomA = (float) (bottomRGBA >> 24 & 255) / 255.0F;
        float bottomR = (float) (bottomRGBA >> 16 & 255) / 255.0F;
        float bottomG = (float) (bottomRGBA >> 8 & 255) / 255.0F;
        float bottomB = (float) (bottomRGBA & 255) / 255.0F;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        buffer.pos(xRight, yTop, zLevel).color(topR, topG, topB, topA).endVertex();
        buffer.pos(xLeft, yTop, zLevel).color(topR, topG, topB, topA).endVertex();
        buffer.pos(xLeft, yBottom, zLevel).color(bottomR, bottomG, bottomB, bottomA).endVertex();
        buffer.pos(xRight, yBottom, zLevel).color(bottomR, bottomG, bottomB, bottomA).endVertex();
        tessellator.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
    }

    /** A tooltip queued during the foreground pass, in GUI-relative coordinates. */
    private static String queuedTooltip = null;
    private static int queuedX = 0, queuedY = 0;

    /**
     * Queues a tooltip for drawing at the end of the frame.
     * <p>
     * Drawing immediately would depend on whatever matrix translation happens to be active at the call site, which is
     * how tooltips ended up detached from the cursor. Queuing lets everything be drawn once, in one known space.
     */
    public static void queueTooltip(int guiRelativeX, int guiRelativeY, String message) {
        if (message == null || message.isEmpty()) {
            return;
        }
        queuedTooltip = message;
        queuedX = guiRelativeX;
        queuedY = guiRelativeY;
    }

    /** Queues a tooltip anchored at the mouse cursor of this widget. */
    public final void drawTooltip(int x, int y, String message) {
        // fgAbsX/fgAbsY are content space; subtract the scroll to get GUI-relative space.
        queueTooltip(this.fgAbsX + x, this.fgAbsY - hostScrollY + y, message);
    }

    /**
     * Draws the queued tooltip. Must be called with the matrix at the GUI origin (i.e. before the outer pop), in the
     * same space the cursor is reported in.
     */
    public static void drawQueuedTooltip() {
        if (queuedTooltip == null) {
            return;
        }
        String message = queuedTooltip;
        queuedTooltip = null;

        FontRenderer fontRenderer = Minecraft.getMinecraft().fontRenderer;
        final String[] msgLines = message.split("\n");
        int width = 0;
        for (String line : msgLines) {
            width = Math.max(width, fontRenderer.getStringWidth(line));
        }
        int height = 8 + (msgLines.length > 1 ? 2 + (msgLines.length - 1) * 10 : 0);

        int drawX = queuedX + 12;
        int drawY = queuedY - 12;

        // Clamp inside the window. queuedX/queuedY are GUI-relative, so add the GUI origin before comparing.
        net.minecraft.client.gui.ScaledResolution res =
                new net.minecraft.client.gui.ScaledResolution(Minecraft.getMinecraft());
        int screenX = hostGuiLeft + drawX;
        int screenY = hostGuiTop + drawY;
        if (screenX + width + 6 > res.getScaledWidth()) {
            screenX = res.getScaledWidth() - width - 6;
        }
        if (screenY + height + 6 > res.getScaledHeight()) {
            screenY = res.getScaledHeight() - height - 6;
        }
        if (screenX < 2) {
            screenX = 2;
        }
        if (screenY < 2) {
            screenY = 2;
        }
        drawX = screenX - hostGuiLeft;
        drawY = screenY - hostGuiTop;

        GlStateManager.pushMatrix();
        net.minecraft.client.renderer.RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        int zLevel = 300;

        final int color1 = 0xf0100010;
        drawGradientRect(drawX - 3, drawY - 4, drawX + width + 3, drawY - 3, color1, color1, zLevel);
        drawGradientRect(drawX - 3, drawY + height + 3, drawX + width + 3, drawY + height + 4, color1, color1, zLevel);
        drawGradientRect(drawX - 3, drawY - 3, drawX + width + 3, drawY + height + 3, color1, color1, zLevel);
        drawGradientRect(drawX - 4, drawY - 3, drawX - 3, drawY + height + 3, color1, color1, zLevel);
        drawGradientRect(drawX + width + 3, drawY - 3, drawX + width + 4, drawY + height + 3, color1, color1, zLevel);

        final int color2 = 0x505000ff;
        final int color3 = (color2 & 0xfefefe) >> 1 | color2 & 0xff000000;
        drawGradientRect(drawX - 3, drawY - 3 + 1, drawX - 3 + 1, drawY + height + 3 - 1, color2, color3, zLevel);
        drawGradientRect(drawX + width + 2, drawY - 3 + 1, drawX + width + 3, drawY + height + 3 - 1, color2, color3,
                zLevel);
        drawGradientRect(drawX - 3, drawY - 3, drawX + width + 3, drawY - 3 + 1, color2, color2, zLevel);
        drawGradientRect(drawX - 3, drawY + height + 2, drawX + width + 3, drawY + height + 3, color3, color3, zLevel);

        for (int i = 0; i < msgLines.length; i++) {
            String line = msgLines[i];
            line = (i == 0 ? "\u00a7" + Integer.toHexString(15) : "\u00a7" + Integer.toHexString(7)) + line;
            fontRenderer.drawStringWithShadow(line, drawX, drawY, -1);
            drawY += (i == 0 ? 2 : 0) + 10;
        }
        GlStateManager.popMatrix();
        GlStateManager.enableDepth();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
