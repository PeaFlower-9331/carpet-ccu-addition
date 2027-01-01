package com.ccu.addition;

import carpet.CarpetServer;
import com.ccu.addition.CcuRules.FrogFarmMode;
import com.ccu.addition.feature.FrogFarm;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

public class FrogFarmTest {
	private static boolean active(Frog frog) {
		return ((FrogFarm.Participant) frog).ccu$inFrogFarm();
	}

	private static MagmaCube cube(GameTestHelper test, float x, float y, float z, int size) {
		MagmaCube cube = test.spawn(EntityType.MAGMA_CUBE, x, y, z);
		cube.setSize(size, true);
		cube.setNoAi(true);
		cube.setNoGravity(true);
		return cube;
	}

	private static int lights(Frog frog) {
		return frog.level().getEntitiesOfClass(ItemEntity.class, frog.getBoundingBox().inflate(6)).stream()
				.map(ItemEntity::getItem)
				.filter(stack -> stack.is(Items.PEARLESCENT_FROGLIGHT) || stack.is(Items.VERDANT_FROGLIGHT)
						|| stack.is(Items.OCHRE_FROGLIGHT))
				.mapToInt(stack -> stack.getCount()).sum();
	}

	@GameTest(maxTicks = 6300)
	public void froglights(GameTestHelper test) {
		test.assertTrue(CarpetServer.settingsManager.getCarpetRule("frogFarmOptimization") != null, "rule missing");
		test.assertTrue(CcuRules.frogFarmOptimization == FrogFarmMode.OFF, "default must be off");
		CcuRules.frogFarmOptimization = FrogFarmMode.FREEZE;
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) test.setBlock(x, 0, z, Blocks.STONE);
		}
		Frog frog = test.spawn(EntityType.FROG, 3.5f, 3f, 3.5f);
		((FrogFarm.Participant) frog).ccu$recordMagmaMeal(test.getLevel().getGameTime());
		Frog[] neighbors = new Frog[5];
		for (int i = 0; i < 5; i++) {
			neighbors[i] = test.spawn(EntityType.FROG, 1.5f + i, 1f, 6.5f);
			neighbors[i].setNoAi(true);
		}
		double height = frog.getY();
		Vec3 original = neighbors[4].position();
		neighbors[4].setPos(frog.position().add(0, 8, 0));
		test.assertTrue(FrogFarm.crowded(test.getLevel(), frog), "8 blocks must be inclusive");
		neighbors[4].setPos(frog.position().add(0, 8, 0.5));
		test.assertTrue(!FrogFarm.crowded(test.getLevel(), frog), "must use a sphere, not a box");
		neighbors[4].setPos(original);
		MagmaCube close = cube(test, 4.7f, 3f, 3.5f, 1);
		MagmaCube large = cube(test, 2.2f, 3f, 3.5f, 2);
		MagmaCube far = cube(test, 3.5f, 3f, 1.5f, 1);
		var slime = test.spawn(EntityType.SLIME, 3.5f, 3f, 4.7f);
		slime.setSize(1, true);
		slime.setNoGravity(true);
		slime.setNoAi(true);
		test.runAtTickTime(21, () -> {
			test.assertTrue(active(frog) && frog.getY() == height, "freeze did not suspend gravity");
			test.assertTrue(!active(neighbors[0]), "NoAI frog took part");
			test.assertTrue(!close.isAlive() && lights(frog) == 1, "freeze did not produce one froglight");
			test.assertTrue(large.isAlive() && far.isAlive() && slime.isAlive(), "invalid target eaten");
			large.discard();
			far.discard();
			slime.discard();
			CcuRules.frogFarmOptimization = FrogFarmMode.AI;
		});
		test.runAtTickTime(35, () -> {
			test.assertTrue(active(frog) && frog.getY() < height, "AI mode should allow falling");
			cube(test, 4.7f, 1f, 3.5f, 1);
		});
		test.runAtTickTime(55, () -> {
			test.assertTrue(lights(frog) == 2, "AI mode did not produce a second froglight");
			neighbors[4].discard();
		});
		test.runAtTickTime(77, () -> {
			test.assertTrue(!active(frog), "four neighbors should not activate the rule");
			neighbors[4] = test.spawn(EntityType.FROG, 5.5f, 1f, 6.5f);
			neighbors[4].setNoAi(true);
		});
		test.runAtTickTime(99, () -> {
			test.assertTrue(active(frog), "five neighbors should reactivate the rule");
			CcuRules.frogFarmOptimization = FrogFarmMode.OFF;
		});
		test.runAtTickTime(101, () -> {
			test.assertTrue(!active(frog) && frog.getTongueTarget().isEmpty(), "failed to restore vanilla");
			test.killAllEntities();
			checkSharedPrey(test);
		});
	}

	private void checkSharedPrey(GameTestHelper test) {
		CcuRules.frogFarmOptimization = FrogFarmMode.FREEZE;
		Frog left = test.spawn(EntityType.FROG, 2.8f, 2f, 3.32f);
		Frog right = test.spawn(EntityType.FROG, 5.2f, 2f, 3.5f);
		((FrogFarm.Participant) left).ccu$recordMagmaMeal(test.getLevel().getGameTime());
		((FrogFarm.Participant) right).ccu$recordMagmaMeal(test.getLevel().getGameTime());
		for (int i = 0; i < 4; i++) test.spawn(EntityType.FROG, 2f + i, 1f, 6.5f).setNoAi(true);
		MagmaCube shared = cube(test, 4f, 2f, 3.5f, 1);
		test.setBlock(2, 2, 2, Blocks.STONE);
		MagmaCube hidden = cube(test, 2.8f, 2f, 1.68f, 1);
		for (int i = 102; i < 122; i++) {
			test.runAtTickTime(i, () -> {
				test.assertTrue(left.getTarget() != hidden, "tongue went through a wall");
				test.assertTrue(left.getTarget() != shared || right.getTarget() != shared, "double claim");
			});
		}
		test.runAtTickTime(123, () -> {
			test.assertTrue(!shared.isAlive() && hidden.isAlive(), "alive: shared=" + shared.isAlive() + " hidden=" + hidden.isAlive() + " farm=" + active(left) + " dist=" + left.distanceTo(shared));
			test.assertTrue(lights(left) == 1, "shared prey should drop exactly one light");
			test.killAllEntities();
			checkMealWindow(test);
		});
	}

	private static CompoundTag save(Frog frog) {
		var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, frog.registryAccess());
		frog.saveWithoutId(output);
		return output.buildResult();
	}

	// 只指定目标，接下来由原版大脑执行寻路、出舌和吞食。
	private static void target(GameTestHelper test, Frog frog, LivingEntity prey) {
		var brain = frog.getBrain();
		brain.stopAll(test.getLevel(), frog);
		frog.getNavigation().stop();
		frog.setPos(test.absoluteVec(new Vec3(3.5, 1, 3.5)));
		frog.setDeltaMovement(Vec3.ZERO);
		frog.setOnGround(true);
		brain.eraseMemory(MemoryModuleType.WALK_TARGET);
		brain.setMemory(MemoryModuleType.ATTACK_TARGET, prey);
		brain.setActiveActivityIfPossible(Activity.TONGUE);
	}

	private void checkMealWindow(GameTestHelper test) {
		String key = "ccu:last_small_magma_cube_meal";
		var level = test.getLevel();
		Frog frog = test.spawn(EntityType.FROG, 3.5f, 1f, 3.5f);
		for (int i = 0; i < 5; i++) test.spawn(EntityType.FROG, 1.5f + i, 1f, 6.5f).setNoAi(true);
		test.runAtTickTime(148, () -> {
			test.assertTrue(!active(frog), "crowding alone must not activate optimization");
			var slime = test.spawn(EntityType.SLIME, 4.7f, 1f, 3.5f);
			slime.setSize(1, true);
			slime.setNoAi(true);
			target(test, frog, slime);
			test.runAtTickTime(165, () -> {
				test.assertTrue(!slime.isAlive() && !active(frog) && !save(frog).contains(key), "slime counted as a meal");
				var failed = cube(test, 4.7f, 1f, 3.5f, 1);
				failed.setInvulnerable(true);
				target(test, frog, failed);
				test.runAtTickTime(182, () -> {
					test.assertTrue(failed.isAlive() && !active(frog) && !save(frog).contains(key), "failed bite counted");
					failed.discard();
					target(test, frog, cube(test, 4.7f, 1f, 3.5f, 1));
				});
			});
		});
		test.runAtTickTime(201, () -> {
			long first = save(frog).getLongOr(key, -1);
			test.assertTrue(first >= 0 && active(frog) && lights(frog) == 1, "vanilla meal not recorded");
			var observer = test.spawn(EntityType.FROG, 1f, 1f, 1f);
			cube(test, 4.7f, 1f, 3.5f, 1);
			test.runAtTickTime(226, () -> {
				CompoundTag data = save(frog);
				long last = data.getLongOr(key, -1);
				test.assertTrue(active(frog) && last > first && lights(frog) == 2, "optimized meal did not refresh");
				test.assertTrue(!active(observer) && !save(observer).contains(key), "other frog inherited meal");
				observer.discard();
				var copy = EntityType.FROG.create(level, EntitySpawnReason.LOAD);
				copy.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data));
				test.assertTrue(save(copy).getLongOr(key, -1) == last, "save/load lost meal time");
				long expiry = test.getTick() + last + 6000 - level.getGameTime();
				test.runAtTickTime(expiry - 100, () -> {
					test.assertTrue(frog.hurtServer(level, frog.damageSources().onFire(), 1), "freeze damage failed");
				});
				test.runAtTickTime(expiry - 65, () -> {
					test.assertTrue(!frog.getBrain().hasMemoryValue(MemoryModuleType.IS_PANICKING), "freeze ran panic");
					CcuRules.frogFarmOptimization = FrogFarmMode.AI;
				});
				test.runAtTickTime(expiry - 50, () -> {
					test.assertTrue(frog.hurtServer(level, frog.damageSources().onFire(), 1), "AI damage failed");
				});
				test.runAtTickTime(expiry - 1, () -> {
					test.assertTrue(active(frog), "window ended early");
					test.assertTrue(!frog.getBrain().hasMemoryValue(MemoryModuleType.IS_PANICKING), "AI ran panic");
				});
				test.runAtTickTime(expiry + 1, () -> {
					test.assertTrue(!active(frog) && !save(frog).contains(key), "window did not expire");
					var large = cube(test, 4.7f, 1f, 3.5f, 2);
					float health = frog.getHealth();
					large.push(frog);
					test.assertTrue(frog.getHealth() == health, "magma cube collision damaged frog");
				});
				test.runAtTickTime(expiry + 28, () -> {
					test.assertTrue(!frog.getBrain().hasMemoryValue(MemoryModuleType.IS_PANICKING), "proximity caused panic");
					test.assertTrue(frog.hurtServer(level, frog.damageSources().onFire(), 1), "vanilla damage failed");
				});
				test.runAtTickTime(expiry + 58, () -> {
					test.assertTrue(frog.getBrain().hasMemoryValue(MemoryModuleType.IS_PANICKING), "vanilla panic did not resume");
					CcuRules.frogFarmOptimization = FrogFarmMode.OFF;
					test.succeed();
				});
			});
		});
	}
}
