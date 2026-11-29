package me.eigenraven.personalspace.block;

import net.minecraft.client.model.ModelBook;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

import org.lwjgl.opengl.GL11;

public class RenderPortal extends TileEntitySpecialRenderer<PortalTileEntity> {

    private static final ResourceLocation BOOK_TEXTURE = new ResourceLocation(
            "textures/entity/enchanting_table_book.png");
    private final ModelBook bookModel = new ModelBook();

    /**
     * Routes this renderer through {@code RenderGlobal.setTileEntities}, which is re-collected every frame, instead of
     * {@code CompiledChunk.tileEntities}, which is snapshotted when the chunk is compiled.
     * <p>
     * When a chunk arrives from the server the client tile entity does not exist yet at compile time
     * ({@code Chunk.read} does not create tile entities, and {@code RenderChunk} looks them up with
     * {@code EnumCreateEntityType.CHECK}, which never creates one). The tile entity is created a moment later, after
     * the chunk has already been baked, and nothing rebuilds that chunk again - so a non-global renderer is dropped
     * and the book only appears for portals that are placed while playing.
     */
    @Override
    public boolean isGlobalRenderer(PortalTileEntity portal) {
        return true;
    }

    @Override
    public void render(PortalTileEntity portal, double x, double y, double z, float partialTickTime, int destroyStage,
            float alpha) {
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x + 0.5F, (float) y + 0.75F, (float) z + 0.5F);

        float animTick = (float) portal.tickCount + partialTickTime;
        GlStateManager.translate(0.0F, 0.1F + MathHelper.sin(animTick * 0.1F) * 0.01F, 0.0F);

        float facingAngle = (float) Math.atan2(portal.facing.getZOffset(), portal.facing.getXOffset());
        GlStateManager.rotate(-facingAngle * 180.0F / (float) Math.PI, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(80.0F, 0.0F, 0.0F, 1.0F);
        this.bindTexture(BOOK_TEXTURE);

        float interpPage = portal.prevPagePosition + (portal.pagePosition - portal.prevPagePosition) * partialTickTime;
        float rightPageFlip = interpPage + 0.25F;
        float leftPageFlip = interpPage + 0.75F;
        rightPageFlip = (rightPageFlip - (float) MathHelper.fastFloor(rightPageFlip)) * 1.6F - 0.3F;
        leftPageFlip = (leftPageFlip - (float) MathHelper.fastFloor(leftPageFlip)) * 1.6F - 0.3F;
        rightPageFlip = MathHelper.clamp(rightPageFlip, 0.0F, 1.0F);
        leftPageFlip = MathHelper.clamp(leftPageFlip, 0.0F, 1.0F);

        GlStateManager.enableCull();
        this.bookModel.render(null, animTick, rightPageFlip, leftPageFlip, 1.0F, 0.0F, 0.0625F);
        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
