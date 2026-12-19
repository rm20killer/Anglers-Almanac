package dev.rm20.anglersalmanac.Commands;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.time.WorldTimeResource;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.WorldMapTracker;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import dev.rm20.anglersalmanac.AnglersAlmanac;
import dev.rm20.anglersalmanac.Metadata.FishingContext;
import dev.rm20.anglersalmanac.Metadata.FishingModifier;
import dev.rm20.anglersalmanac.Metadata.ZoneInfo;
import dev.rm20.anglersalmanac.Models.FishLootManager;
import dev.rm20.anglersalmanac.Models.FishSize;
import dev.rm20.anglersalmanac.Models.MinigameRodStats;
import dev.rm20.anglersalmanac.Registration.CommandInfo;
import dev.rm20.anglersalmanac.Utils.EnvironmentParser;
import dev.rm20.anglersalmanac.Utils.FishSizeCalculator;
import dev.rm20.anglersalmanac.Utils.TimeUtils;
import dev.rm20.anglersalmanac.Utils.Validator.TimePeriod;
import dev.rm20.anglersalmanac.api.AnglersAlmanacAPI;

import javax.annotation.Nonnull;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

@CommandInfo(
        name = "simfish",
        description = "Simulates 100 fishing rolls at current location with depth 3"
)
public class SimulateFishingCommand extends AbstractPlayerCommand {

    public SimulateFishingCommand(String name, String description) {
        super(name, description);
        requirePermission("AnglersAlmanac.admin");
    }

    @Override
    protected void execute(@Nonnull CommandContext commandContext, @Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> ref, @Nonnull PlayerRef playerRef, @Nonnull World world) {
        if(!playerRef.hasPermission("AnglersAlmanac.admin"))
        {
            commandContext.sendMessage(Message.translation("anglersalmanac.cmd.error.noPerms"));
            return;
        }
        Player player = store.getComponent(ref, Player.getComponentType());
        if(player == null)
        {
            commandContext.sendMessage(Message.translation("anglersalmanac.cmd.error.notPlayer"));
            return;
        }

        var transform = store.getComponent(ref, TransformComponent.getComponentType());
        double y = (transform != null) ? transform.getPosition().y : 0;

        WorldTimeResource timeResource = store.getResource(WorldTimeResource.getResourceType());
        TimePeriod timeKeyword = TimeUtils.getTimePeriod(timeResource.getGameTime().toString());

        WorldMapTracker worldMapTracker = playerRef.getWorldMapTracker(); // Hytale 0.8: the tracker is the PlayerRef's
        WorldMapTracker.ZoneDiscoveryInfo currentZone = worldMapTracker != null ? worldMapTracker.getCurrentZone() : null;
        String zone = "Unknown";
        int tier = 1;
        String region = "Unknown";
        String biome = "Unknown";
        if (currentZone != null) {
            ZoneInfo info = EnvironmentParser.parse(currentZone.regionName());
            if (info != null) {
                zone = info.zone();
                tier = info.tier();
            }
            region = currentZone.zoneName();
        }
        if (worldMapTracker != null && worldMapTracker.getCurrentBiomeName() != null) {
            biome = worldMapTracker.getCurrentBiomeName();
        }

        FishingContext locationInfo = new FishingContext(
                timeKeyword,
                timeResource.getMoonPhase(),
                zone,
                tier,
                region,
                biome,
                y,
                "clear",
                20,
                null,
                1
        );

        InventoryComponent.Hotbar hotbar = store.getComponent(ref, InventoryComponent.Hotbar.getComponentType());
        ItemStack heldItem = hotbar != null ? hotbar.getActiveItem() : null;
        FishingModifier.Modifiers rodMods = null;
        if (heldItem != null) {
            rodMods = MinigameRodStats.getModifiersFromRodId(heldItem.getItemId());
        }
        FishingModifier.Modifiers modifiers = FishingModifier.mergeModifiers(rodMods);

        boolean fishSizesEnabled = Boolean.TRUE.equals(AnglersAlmanacAPI.getConfig().get().getEnableFishSizes());
        Map<String, Integer> results = new HashMap<>();
        Map<FishSize, Integer> sizeCounts = new EnumMap<>(FishSize.class);
        for (FishSize s : FishSize.values()) {
            sizeCounts.put(s, 0);
        }
        int totalRolls = 1000;
        int failures = 0;

        for (int i = 0; i < totalRolls; i++) {
            FishLootManager lootEntry = FishLootManager.getRandomWeightedLoot(locationInfo, modifiers);
            if (lootEntry != null && lootEntry.getItemID() != null) {
                results.merge(lootEntry.getItemID(), 1, Integer::sum);
                if (fishSizesEnabled && lootEntry.getItemID().startsWith("Fish_")) {
                    FishSize size = FishSizeCalculator.rollSize(locationInfo, modifiers, lootEntry);
                    sizeCounts.merge(size, 1, Integer::sum);
                }
            } else {
                failures++;
            }
        }

        logSimulation(locationInfo, modifiers, results, fishSizesEnabled ? sizeCounts : null, totalRolls, failures);
        commandContext.sendMessage(Message.translation("anglersalmanac.cmd.sim.done"));
    }


    private void logSimulation(FishingContext ctx, FishingModifier.Modifiers modifiers,
                               Map<String, Integer> results, Map<FishSize, Integer> sizeCounts,
                               int total, int fails) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n === FISHING SIMULATION (n=").append(total).append(") ===");
        sb.append("\n Location: ").append(ctx.biome()).append(" | Tier: ").append(ctx.tier());
        sb.append("\n Depth: 20 | Time: ").append(ctx.time().getKeyword());
        if (modifiers != null) {
            sb.append(String.format("\n Active Modifiers: Catch Speed: %.2fx | Size Skew: %+.2f",
                    modifiers.catchSpeed > 0.001f ? modifiers.catchSpeed : 1.0f, modifiers.sizeSkew));
        }
        sb.append("\n-------------------------------------------");
        results.forEach((id, count) -> {
            sb.append(String.format("\n- %-25s : %d%% (%d)", id, (count * 100 / total), count));
        });
        if (fails > 0) {
            sb.append(String.format("\n- %-25s : %d%% (%d)", "EMPTY_ROLL (Fail)", (fails * 100 / total), fails));
        }
        if (sizeCounts != null) {
            sb.append("\n-------------------------------------------");
            sb.append("\n Fish Size Distribution:");
            for (FishSize size : FishSize.values()) {
                int count = sizeCounts.getOrDefault(size, 0);
                int pct = (count * 100) / total;
                sb.append(String.format("\n- %-4s (x%.2f) : %2d%% (%d)", size.name(), size.getValueMultiplier(), pct, count));
            }
        }
        sb.append("\n===========================================");

        AnglersAlmanac.LOGGER.atInfo().log(sb.toString());
    }
}