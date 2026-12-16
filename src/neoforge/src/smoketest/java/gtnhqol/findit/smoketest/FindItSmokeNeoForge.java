package gtnhqol.findit.smoketest;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** NeoForge entry of FindIt's test driver ({@link FindItSmoke}). */
@Mod(value = "findit_smoketest", dist = Dist.CLIENT)
public final class FindItSmokeNeoForge {
    public FindItSmokeNeoForge() {
        FindItSmoke core = new FindItSmoke();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> core.tick());
    }
}
