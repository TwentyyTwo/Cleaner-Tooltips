package net.twentyytwo.cleanertooltips.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import draylar.tiered.api.ModifierUtils;
import draylar.tiered.reforge.ReforgeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.twentyytwo.cleanertooltips.CleanerTooltips.IconAttributeTooltip;
import net.twentyytwo.cleanertooltips.util.AttributeHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Pseudo
@Mixin(ReforgeScreen.class)
public abstract class ReforgeScreenMixin {

    @Unique
    private ResourceLocation cleanerTooltips$hoveredModifierId = null;

    @Unique
    private IconAttributeTooltip cleanerTooltips$iconTooltip = null;

    @Inject(method = "render", at = @At("HEAD"))
    private void resetHoveredModifierId(CallbackInfo ci) {
        this.cleanerTooltips$hoveredModifierId = null;
    }

    @Inject(
            method = "render",
            at = @At(value = "INVOKE", target = "Ldraylar/tiered/api/ModifierUtils;setItemStackAttributeWithId(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/resources/ResourceLocation;)V")
    )
    private void setHoveredModifierId(CallbackInfo ci, @Local(name = "id") ResourceLocation id) {
        this.cleanerTooltips$hoveredModifierId = id;
    }

    @WrapOperation(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;renderComponentTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;II)V"
            )
    )
    private void replaceRenderCall(GuiGraphics instance, Font font, List<Component> tooltipLines, int mouseX, int mouseY, Operation<Void> original) {
        ItemStack previewStack = ((ReforgeScreen) (Object) this).getMenu().getSlot(1).getItem().copy();
        ModifierUtils.setItemStackAttributeWithId(previewStack, this.cleanerTooltips$hoveredModifierId);

        if (AttributeHelper.canAddIconAttributes(previewStack) && this.cleanerTooltips$hoveredModifierId != null) {
            instance.renderTooltip(font, tooltipLines, previewStack.getTooltipImage(), mouseX, mouseY);
        } else {
            original.call(instance, font, tooltipLines, mouseX, mouseY);
        }
    }

    @Inject(method = "buildPreviewTooltip", at = @At("RETURN"))
    private void gatherIconTooltip(ItemStack preview, CallbackInfoReturnable<List<Component>> cir) {
        this.cleanerTooltips$iconTooltip = null;
        if (AttributeHelper.canAddIconAttributes(preview)) {
            this.cleanerTooltips$iconTooltip = IconAttributeTooltip.fromStack(preview);
        }
    }

    @Inject(
            method = "renderPreviewPanel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/Font;split(Lnet/minecraft/network/chat/FormattedText;I)Ljava/util/List;",
                    ordinal = 1
            )
    )
    private void renderIconTooltip(GuiGraphics context, CallbackInfo ci, @Local(ordinal = 6) LocalIntRef ly,
                                   @Local(ordinal = 10) int li, @Local List<Component> lines) {
        if (this.cleanerTooltips$iconTooltip == null) return;

        if (li == 2) {
            this.cleanerTooltips$iconTooltip.renderImage(Minecraft.getInstance().font, 6, ly.get(), context);
            ly.set(ly.get() + 11);
            this.cleanerTooltips$iconTooltip = null;
        } else if (li == lines.size() - 1) {
            this.cleanerTooltips$iconTooltip.renderImage(Minecraft.getInstance().font, 6, ly.get() + 11, context);
        }
    }

    @ModifyReturnValue(method = "previewPanelContentSize", at = @At("TAIL"), remap = false)
    private int[] fixIconTooltipSize(int[] original, @Local ItemStack preview) {
        if (this.cleanerTooltips$iconTooltip == null) return original;

        int width = IconAttributeTooltip.fromStack(preview).getWidth(Minecraft.getInstance().font);
        // because the original width includes the padding (12), we have to subtract it before comparing.
        return new int[]{Math.max(original[0] - 12, width) + 12, original[1] + 11};
    }
}
