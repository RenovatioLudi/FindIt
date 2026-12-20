package gtnhqol.findit.smoketest;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Forge entry of FindIt's test driver ({@link FindItSmoke}). */
@Mod("findit_smoketest")
public final class FindItSmokeForge {
    public FindItSmokeForge() {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        FindItSmoke core = new FindItSmoke();
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) core.tick();
        });
    }
}
