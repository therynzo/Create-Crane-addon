package com.createcrane;

import com.createcrane.net.Network;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(CreateCrane.ID)
public class CreateCrane {
    public static final String ID = "createcrane";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final DeferredBlock<DashboardBlock> DASHBOARD = BLOCKS.register("dashboard",
            () -> new DashboardBlock(BlockBehaviour.Properties.of().strength(2f).sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredItem<BlockItem> DASHBOARD_ITEM = ITEMS.registerSimpleBlockItem(DASHBOARD);
    public static final DeferredBlock<HydraulicBlock> HYDRAULIC = BLOCKS.register("hydraulic_cylinder",
            () -> new HydraulicBlock(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredItem<BlockItem> HYDRAULIC_ITEM = ITEMS.registerSimpleBlockItem(HYDRAULIC);
    public static final DeferredBlock<HydraulicAnchorBlock> ANCHOR = BLOCKS.register("hydraulic_anchor",
            () -> new HydraulicAnchorBlock(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredItem<Item> ANCHOR_ITEM = ITEMS.register("hydraulic_anchor",
            () -> new HydraulicAnchorItem(ANCHOR.get(), new Item.Properties()));
    public static final DeferredItem<Item> JOYSTICK = ITEMS.registerSimpleItem("joystick");
    public static final DeferredItem<Item> BUTTON = ITEMS.registerSimpleItem("button");
    public static final DeferredItem<Item> PUSH_BUTTON = ITEMS.registerSimpleItem("push_button");
    public static final DeferredItem<Item> TOGGLE_SWITCH = ITEMS.registerSimpleItem("toggle_switch");
    public static final DeferredItem<Item> STOP_BUTTON = ITEMS.registerSimpleItem("stop_button");
    public static final DeferredItem<Item> LINK_REMOTE = ITEMS.register("link_remote",
            () -> new LinkRemoteItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> LINK_CUTTER = ITEMS.register("link_cutter",
            () -> new LinkCutterItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DashboardBlockEntity>> DASHBOARD_BE =
            BLOCK_ENTITIES.register("dashboard",
                    () -> BlockEntityType.Builder.of(DashboardBlockEntity::new, DASHBOARD.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HydraulicBlockEntity>> HYDRAULIC_BE =
            BLOCK_ENTITIES.register("hydraulic_cylinder",
                    () -> BlockEntityType.Builder.of(HydraulicBlockEntity::new, HYDRAULIC.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<LinkMenu>> LINK_MENU =
            MENUS.register("links", () -> IMenuTypeExtension.create(LinkMenu::new));

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.createcrane"))
                .withTabFactory(BannerTab::new)
                .icon(() -> JOYSTICK.get().getDefaultInstance())
                .displayItems((params, out) -> {
                    out.accept(DASHBOARD_ITEM.get());
                    out.accept(HYDRAULIC_ITEM.get());
                    out.accept(ANCHOR_ITEM.get());
                    out.accept(JOYSTICK.get());
                    out.accept(BUTTON.get());
                    out.accept(PUSH_BUTTON.get());
                    out.accept(TOGGLE_SWITCH.get());
                    out.accept(STOP_BUTTON.get());
                    out.accept(LINK_REMOTE.get());
                    out.accept(LINK_CUTTER.get());
                })
                .build());
    }

    public CreateCrane(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        TABS.register(bus);
        // Contraption types can only be added while registries are open, so wait for the register event.
        bus.addListener((RegisterEvent event) -> {
            if (event.getRegistryKey().equals(Registries.BLOCK))
                CraneContraptions.init();
        });
        bus.addListener(Network::register);
        NeoForge.EVENT_BUS.addListener(CreateCrane::allowSneakUse);
    }

    /** Lets shift + right-click reach the dashboard even with something in the off hand. */
    private static void allowSneakUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity().isShiftKeyDown() && event.getEntity().getMainHandItem().isEmpty()
                && (event.getLevel().getBlockState(event.getPos()).is(DASHBOARD.get())
                || event.getLevel().getBlockState(event.getPos()).is(HYDRAULIC.get())))
            event.setUseBlock(TriState.TRUE);
    }
}
