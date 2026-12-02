package marvis.scanner.world;

import net.minecraft.core.BlockPos;

public record Found(BlockPos pos, Category cat, String name) {}
