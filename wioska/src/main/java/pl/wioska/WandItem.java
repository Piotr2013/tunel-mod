package pl.wioska;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Klik pracownika = wybor. Potem klik: lozko, skrzynia albo miejsce pracy. */
public class WandItem extends Item {
    private static final String KEY = "pracownik";

    public WandItem(Properties p) {
        super(p);
    }

    static void select(ItemStack wand, Worker w, Player player) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID(KEY, w.getUUID());
        wand.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        if (w.job() == Worker.Job.MINER) say(player, "Wybrano: " + w.getName().getString() + ". Kliknij skrzynię, łóżko albo dwa rogi terenu. Kucnij i kliknij blok, żeby dodać go do listy.");
        else say(player, "Wybrano: " + w.getName().getString() + ". Kliknij łóżko, skrzynię albo miejsce pracy.");
    }

    @Nullable
    private static Worker selected(ItemStack wand, ServerLevel level) {
        CompoundTag tag = wand.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.hasUUID(KEY) && level.getEntity(tag.getUUID(KEY)) instanceof Worker w && w.isAlive() ? w : null;
    }

    static void say(Player p, String text) {
        p.sendSystemMessage(Component.literal("[Wioska] " + text));
    }

    /** Przed blokiem, zeby lozko nie kladlo gracza spac, a skrzynia sie nie otwierala. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext c) {
        Player player = c.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (!(c.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos pos = c.getClickedPos();
        BlockState s = level.getBlockState(pos);
        Worker w = selected(stack, level);
        if (w != null && w.job() == Worker.Job.MINER && player.isSecondaryUseActive()) {
            w.toggle(s.getBlock(), player);
        } else if (s.getBlock() instanceof BedBlock) {
            House house = House.scan(level, House.bedHead(pos, s));
            house.report(level).forEach(line -> say(player, line));
            if (w == null) say(player, "Żeby ktoś tu zamieszkał, kliknij najpierw pracownika.");
            else if (!house.ready()) say(player, "Popraw dom i kliknij łóżko jeszcze raz.");
            else {
                Worker other = Worker.livingIn(level, house.bed(), w);
                if (other != null) say(player, "To łóżko ma już " + other.getName().getString() + ".");
                else {
                    w.moveIn(house);
                    say(player, "§a" + w.getName().getString() + " wprowadza się!");
                }
            }
        } else if (w == null) {
            say(player, "Kliknij najpierw pracownika. Żeby go zatrudnić, daj villagerowi siekierę, motykę albo kilof.");
        } else if (level.getBlockEntity(pos) instanceof Container) {
            w.setChest(pos);
            say(player, "§a" + w.getName().getString() + " będzie tu odnosić rzeczy i brać jedzenie.");
        } else if (w.job() == Worker.Job.MINER) {
            w.corner(pos, player);
        } else {
            w.setWork(pos);
            say(player, "§a" + w.getName().getString() + " będzie pracować w okolicy tego miejsca.");
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive() && stack.has(DataComponents.CUSTOM_DATA)) {
            stack.remove(DataComponents.CUSTOM_DATA);
            if (!level.isClientSide) say(player, "Nikt nie jest wybrany.");
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_DATA);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.wioska.rozdzka"));
    }
}
