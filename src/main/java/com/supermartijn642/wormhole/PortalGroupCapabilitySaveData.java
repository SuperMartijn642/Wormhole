package com.supermartijn642.wormhole;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Created 25/03/2023 by SuperMartijn642
 */
public class PortalGroupCapabilitySaveData extends SavedData {

    private static final Identifier IDENTIFIER = Identifier.fromNamespaceAndPath("wormhole", "portal_groups");

    private final PortalGroupCapability capability;

    public static void init(ServerLevel level, LevelStorageSource.LevelStorageAccess storage, PortalGroupCapability capability){
        level.getDataStorage().computeIfAbsent(new SavedDataType<>(
            IDENTIFIER,
            () -> {
                PortalGroupCapabilitySaveData saveData = new PortalGroupCapabilitySaveData(capability);
                readLegacyFile(level, storage, capability);
                return saveData;
            },
            new Codec<>() {
                @Override
                public <T> DataResult<Pair<PortalGroupCapabilitySaveData,T>> decode(DynamicOps<T> ops, T input){
                    try{
                        PortalGroupCapabilitySaveData saveData = new PortalGroupCapabilitySaveData(capability);
                        saveData.load((CompoundTag)ops.convertTo(NbtOps.INSTANCE, input));
                        return DataResult.success(Pair.of(saveData, input));
                    }catch(Exception e){
                        return DataResult.error(e::getMessage);
                    }
                }

                @Override
                public <T> DataResult<T> encode(PortalGroupCapabilitySaveData input, DynamicOps<T> ops, T prefix){
                    try{
                        return DataResult.success(NbtOps.INSTANCE.convertTo(ops, input.save()));
                    }catch(Exception e){
                        return DataResult.error(e::getMessage);
                    }
                }
            },
            null
        ));
    }

    private static void readLegacyFile(ServerLevel level, LevelStorageSource.LevelStorageAccess storage, PortalGroupCapability capability){
        // Never replace an existing file, even if it failed to load
        Path dimensionFolder = storage.getDimensionPath(level.dimension());
        if(Files.exists(IDENTIFIER.withSuffix(".dat").resolveAgainst(dimensionFolder.resolve("data"))))
            return;

        // Up to 1.21.11 the file was called 'wormhole_portal_groups.dat' and the vanilla dimensions had their own folders
        Path legacyFolder;
        if(level.dimension() == Level.OVERWORLD)
            legacyFolder = storage.getLevelPath(LevelResource.ROOT);
        else if(level.dimension() == Level.NETHER)
            legacyFolder = storage.getLevelPath(LevelResource.ROOT).resolve("DIM-1");
        else if(level.dimension() == Level.END)
            legacyFolder = storage.getLevelPath(LevelResource.ROOT).resolve("DIM1");
        else
            legacyFolder = dimensionFolder;
        Path legacyFile = legacyFolder.resolve("data").resolve("wormhole_portal_groups.dat");
        if(!Files.exists(legacyFile))
            return;

        try{
            CompoundTag tag = NbtIo.readCompressed(legacyFile, NbtAccounter.unlimitedHeap());
            capability.read(tag.getCompoundOrEmpty("data"));
        }catch(Exception e){
            Wormhole.LOGGER.warn("Failed to read legacy portal groups file '" + legacyFile + "'!", e);
        }
    }

    public PortalGroupCapabilitySaveData(PortalGroupCapability capability){
        this.capability = capability;
    }

    public CompoundTag save(){
        return this.capability.write();
    }

    public void load(CompoundTag tag){
        this.capability.read(tag);
    }

    @Override
    public boolean isDirty(){
        return true;
    }
}
