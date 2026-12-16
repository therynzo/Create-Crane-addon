package com.createcrane;

import com.simibubi.create.api.contraption.ContraptionType;
import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;

/** Registers the kind of moving structure a Hydraulic Cylinder pushes. */
public final class CraneContraptions {
    public static final Holder.Reference<ContraptionType> HYDRAULIC = Registry.registerForHolder(
            CreateBuiltInRegistries.CONTRAPTION_TYPE,
            ResourceLocation.fromNamespaceAndPath(CreateCrane.ID, "hydraulic"),
            new ContraptionType(HydraulicContraption::new));

    private CraneContraptions() {
    }

    /** Touching the class registers the type; call this while the mod is loading. */
    public static void init() {
    }
}
