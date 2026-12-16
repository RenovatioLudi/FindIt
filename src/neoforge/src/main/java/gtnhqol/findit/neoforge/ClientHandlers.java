package gtnhqol.findit.neoforge;

import gtnhqol.findit.Packets;
import gtnhqol.findit.client.FindItClient;

/** Keeps the client classes out of the registration code a dedicated server runs. */
final class ClientHandlers {

    private ClientHandlers() {
    }

    static void blockFound(Packets.BlockFound payload) {
        FindItClient.onBlockFound(payload);
    }

    static void itemFound(Packets.ItemFound payload) {
        FindItClient.onItemFound(payload);
    }
}
