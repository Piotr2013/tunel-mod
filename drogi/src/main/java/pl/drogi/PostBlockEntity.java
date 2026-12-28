package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Okienko na poczcie. Tu auto pocztowe odbiera listy. */
public class PostBlockEntity extends BlockEntity {
    public PostBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.POST_BE.get(), p, s);
    }

    void open(Player p) {
        ItemStack held = p.getMainHandItem();
        if (Staff.striking(level, worldPosition)) {
            Drogi.say(p, "§eZamknięte, pocztowiec strajkuje! §fWłóż wypłatę do skrzyni obok.");
            return;
        }
        if (!Staff.works(level, worldPosition)) {
            Drogi.say(p, "§eZamknięte, nie ma pocztowca. Zatrudnij villagera obok umową o pracę.");
            return;
        }
        if (held.getItem() instanceof LetterItem) {
            LetterItem.send(p, held);
            return;
        }
        MailData data = MailData.get(level);
        int n = data.collect(p);
        long out = data.moving.stream().filter(m -> m.stage != MailData.WRITING).count();
        Drogi.say(p, n > 0 ? "§aOdebrano listów: " + n + "." : "§6Poczta. §fNie ma dla Ciebie listów. W drodze: " + out + ". Znaczek kosztuje " + MailData.STAMP + " zł, prezent trzymaj w drugiej ręce.");
    }
}
