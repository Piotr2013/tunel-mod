package pl.drogi;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class VaultBlockEntity extends BlockEntity {
    static final int START = 500;
    static final int ROB_TICKS = 200;
    /** Srednio jeden napad na 20 minut, i tylko gdy ktos jest w poblizu. */
    private static final int CHANCE = 1200;
    private static final int MIN_CASH = 200;
    int cash;
    int alarm;
    @Nullable Player robber;
    private int robTicks;
    private int ticks;

    public VaultBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.VAULT_BE.get(), p, s);
    }

    void add(int n) {
        cash += n;
        setChanged();
    }

    void serverTick() {
        ticks++;
        if (alarm > 0 && ticks % 20 == 0) {
            for (DeviceBlockEntity d : Places.all(level, worldPosition, DeviceBlockEntity.RANGE, DeviceBlockEntity.class)) {
                if (d.kind() == SecurityBlock.Kind.PANEL && d.alarm == 0 && alarm > 600) d.trigger("Napad na skarbiec!");
            }
        }
        if (alarm > 0 && alarm-- % 10 == 0) {
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 3, alarm % 20 == 0 ? 0.7F : 1.1F);
        }
        if (robber != null) robbing();
        if (ticks % 20 != 0 || alarm > 0 || cash < MIN_CASH || level.random.nextInt(CHANCE) != 0) return;
        if (level.getNearestPlayer(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), 64, false) != null) {
            Robbery.random((ServerLevel) level, worldPosition);
        }
    }

    /** Gracz z pistoletem klika skarbiec. */
    void startRobbery(Player p) {
        if (robber != null || alarm > 0) {
            Drogi.say(p, "§eAlarm już wyje!");
            return;
        }
        Vehicle car = Robbery.blackCar(level, p);
        if (car == null || cash == 0) {
            Drogi.say(p, cash == 0 ? "§eSkarbiec jest pusty." : "§eNa napad przyjeżdża się czarnym autem. Przefarbuj auto czarnym barwnikiem i postaw blisko.");
            return;
        }
        robber = p;
        robTicks = 0;
        alarm = 1200;
        Robbery.wanted(car, "napad na bank");
        Robbery.alarm(level, worldPosition, p.getName().getString() + " napada na bank!");
        Drogi.say(p, "§6Otwierasz skarbiec... §fStój przy nim z bronią 10 sekund.");
    }

    private void robbing() {
        Player p = robber;
        if (!p.isAlive() || p.isRemoved() || !Robbery.armed(p) || p.distanceToSqr(worldPosition.getCenter()) > 36) {
            robber = null;
            Drogi.say(p, "§eNapad przerwany.");
        } else if (++robTicks >= ROB_TICKS) {
            robber = null;
            int n = Math.min(Robbery.MAX_LOOT, cash);
            add(-n);
            Money.give(p, n);
            Vehicle car = Robbery.blackCar(level, p);
            if (car != null) {
                car.loot += n;
                Robbery.wanted(car, "napad na bank");
            }
            Drogi.say(p, "§6Masz " + n + " zł! §fUciekaj, zanim przyjedzie policja.");
        }
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        t.putInt("kasa", cash);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        cash = t.getInt("kasa");
    }
}
