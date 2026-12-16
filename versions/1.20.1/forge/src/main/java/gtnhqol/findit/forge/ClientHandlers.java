package gtnhqol.findit.forge;

import gtnhqol.findit.Packets;
import gtnhqol.findit.client.FindItClient;

/** Keeps the client classes out of the registration code a dedicated server runs. */
final class ClientHandlers {

    private ClientHandlers() {
    }

    static void blockFound(Packets.BlockFound packet) {
        FindItClient.onBlockFound(packet);
    }

    static void itemFound(Packets.ItemFound packet) {
        FindItClient.onItemFound(packet);
    }
}
