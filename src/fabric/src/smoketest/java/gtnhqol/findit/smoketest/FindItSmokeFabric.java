package gtnhqol.findit.smoketest;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/** Fabric entry of FindIt's test driver ({@link FindItSmoke}). */
public final class FindItSmokeFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FindItSmoke core = new FindItSmoke();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> core.tick());
    }
}
