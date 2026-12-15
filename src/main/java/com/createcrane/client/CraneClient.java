package com.createcrane.client;

import com.createcrane.ButtonStyle;
import com.createcrane.CreateCrane;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = CreateCrane.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class CraneClient {
    public static final ModelResourceLocation WHEEL_MODEL = part("steering_wheel");
    public static final ModelResourceLocation LEVER_MODEL = part("throttle_lever");
    private static final String[] COLORS = {"red", "yellow", "green", "blue"};
    /** [style][colour][off, on] */
    public static final ModelResourceLocation[][][] BUTTON_MODELS = new ModelResourceLocation[4][4][2];
    public static final ModelResourceLocation LED_OFF = part("led_off");
    public static final ModelResourceLocation LED_ON = part("led_on");
    public static final ModelResourceLocation GEAR_LOW = part("hydraulic_drive_low");
    public static final ModelResourceLocation GEAR_HIGH = part("hydraulic_drive_high");

    static {
        for (ButtonStyle style : ButtonStyle.values())
            for (int i = 0; i < 4; i++) {
                String name = "button_" + style.name().toLowerCase(java.util.Locale.ROOT) + "_" + COLORS[i];
                BUTTON_MODELS[style.ordinal()][i][0] = part(name + "_off");
                BUTTON_MODELS[style.ordinal()][i][1] = part(name + "_on");
            }
    }

    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(CreateCrane.ID, "block/" + name));
    }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional event) {
        event.register(WHEEL_MODEL);
        event.register(LEVER_MODEL);
        event.register(LED_OFF);
        event.register(LED_ON);
        event.register(GEAR_LOW);
        event.register(GEAR_HIGH);
        for (ModelResourceLocation[][] style : BUTTON_MODELS)
            for (ModelResourceLocation[] button : style) {
                event.register(button[0]);
                event.register(button[1]);
            }
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CreateCrane.DASHBOARD_BE.get(), DashboardRenderer::new);
        event.registerBlockEntityRenderer(CreateCrane.HYDRAULIC_BE.get(), HydraulicRenderer::new);
    }

    @SubscribeEvent
    public static void screens(RegisterMenuScreensEvent event) {
        event.register(CreateCrane.LINK_MENU.get(), LinkScreen::new);
    }
}
