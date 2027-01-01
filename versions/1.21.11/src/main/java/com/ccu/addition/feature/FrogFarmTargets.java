package com.ccu.addition.feature;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Set;

/** 每个维度每轮只查询一次同一个 4×4×4 格子。跨格子的重叠区域也不能重复分配。 */
public final class FrogFarmTargets {
	public interface Provider {
		FrogFarmTargets ccu$targets();
	}

	private static final double REACH = 1.75;
	private static final int CELL_SIZE = 4;
	private final Long2ObjectOpenHashMap<List<MagmaCube>> cells = new Long2ObjectOpenHashMap<>();
	private final Set<MagmaCube> claimed = new ReferenceOpenHashSet<>();

	public void clear() {
		cells.clear();
		claimed.clear();
	}

	public MagmaCube claim(ServerLevel level, Frog frog) {
		BlockPos pos = frog.blockPosition();
		int x = Math.floorDiv(pos.getX(), CELL_SIZE) * CELL_SIZE;
		int y = Math.floorDiv(pos.getY(), CELL_SIZE) * CELL_SIZE;
		int z = Math.floorDiv(pos.getZ(), CELL_SIZE) * CELL_SIZE;
		long key = BlockPos.asLong(x, y, z);
		List<MagmaCube> cubes = cells.get(key);
		if (cubes == null) {
			AABB box = new AABB(x, y, z, x + CELL_SIZE, y + CELL_SIZE, z + CELL_SIZE).inflate(REACH);
			cubes = level.getEntitiesOfClass(MagmaCube.class, box, cube -> cube.isAlive() && Frog.canEat(cube));
			cells.put(key, cubes);
		}
		for (int i = cubes.size() - 1; i >= 0; i--) {
			MagmaCube cube = cubes.get(i);
			if (claimed.contains(cube)) continue;
			if (frog.distanceToSqr(cube) < REACH * REACH && cube.isAlive() && frog.canAttack(cube)
					&& !frog.isAlliedTo(cube) && frog.hasLineOfSight(cube)) {
				claimed.add(cube);
				cubes.remove(i);
				return cube;
			}
		}
		return null;
	}
}
