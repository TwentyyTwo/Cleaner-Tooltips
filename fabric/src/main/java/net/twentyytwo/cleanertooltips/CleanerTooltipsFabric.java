package net.twentyytwo.cleanertooltips;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.twentyytwo.cleanertooltips.CleanerTooltips.IconAttributeComponent;
import net.twentyytwo.cleanertooltips.CleanerTooltips.IconAttributeTooltip;
import net.twentyytwo.cleanertooltips.CleanerTooltips.IconDurabilityComponent;
import net.twentyytwo.cleanertooltips.CleanerTooltips.IconDurabilityTooltip;
import net.twentyytwo.cleanertooltips.config.TooltipsConfig.Position;
import net.twentyytwo.cleanertooltips.util.AttributeManager;
import net.twentyytwo.cleanertooltips.util.TooltipsUtil;

import java.util.ArrayList;
import java.util.List;

import static net.twentyytwo.cleanertooltips.CleanerTooltips.config;
import static net.twentyytwo.cleanertooltips.CleanerTooltips.location;

public class CleanerTooltipsFabric implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        CleanerTooltips.init();
        KeyMappingHelper.registerKeyMapping(CleanerTooltips.HIDE_TOOLTIP, KeyMappingContext.IN_SCREEN);

        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                location("attribute_display.json"), new AttributeManager()
        );
        ClientTickEvents.START_CLIENT_TICK.register(_ -> TooltipsUtil.onTick());

        // Register a mapping of IconAttributeComponent to IconAttributeModifierTooltip
        // or IconDurabilityComponent to IconDurabilityTooltip
        ClientTooltipComponentCallback.EVENT.register(data -> {
            if (data instanceof IconAttributeComponent component) {
                return IconAttributeTooltip.fromComponent(component);
            } else if (data instanceof IconDurabilityComponent component) {
                return new IconDurabilityTooltip(component);
            }
            return null;
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, _) ->
                dispatcher.register(ClientCommands.literal("get_modifier_ids").executes(ctx -> {
                    List<Component> modifierComponents = TooltipsUtil.getMainhandModifierComponents();

                    modifierComponents.forEach(ctx.getSource()::sendFeedback);
                    return modifierComponents.size();
                }))
        );
    }

    /**
     * Returns a list containing any missing components and/or shifts their position.
     * @param components    the list of {@link ClientTooltipComponent}.
     * @return              the modified list.
     */
    public static List<ClientTooltipComponent> getMissingComponents(
            List<ClientTooltipComponent> components) {
        Position position = config.durabilityPos;

        if (!config.durabilityEnabled || position == Position.INLINE) {
            return components;
        }

        List<ClientTooltipComponent> newList = new ArrayList<>(components);
        for (int i = 0; i < newList.size(); i++) {
            if (newList.get(i) instanceof IconAttributeTooltip tooltip) {
                if (TooltipsUtil.isDamageable(tooltip.stack())) {
                    int index = position == Position.BELOW ? i + 1 : newList.size();
                    newList.add(index, new IconDurabilityTooltip(tooltip.stack()));
                }
                return newList;
            } else if (newList.get(i) instanceof IconDurabilityTooltip) {
                if (i != newList.size() - 1 && position == Position.BOTTOM) {
                    newList.add(newList.remove(i));
                }
                return newList;
            }
        }

        return components;
    }
}