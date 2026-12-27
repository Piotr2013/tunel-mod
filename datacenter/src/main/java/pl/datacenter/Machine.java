package pl.datacenter;

import net.minecraft.world.entity.player.Player;

interface Machine {
    void serverTick();

    void clicked(Player p);
}
