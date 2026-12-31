package io.github.lionblaze55.cobaltwing.net;

import io.github.lionblaze55.cobaltwing.core.Names;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;

/** Listens for hosts announcing themselves on the local link. */
public final class Discovery {
    private final Link link;
    public final ArrayList<Found> found = new ArrayList<>();

    public Discovery() throws IOException {
        link = new Link(Protocol.BEACON_PORT);
    }

    /** Listens for hosts calling out, and forgets those that have gone quiet. */
    public void update(float dt) {
        Link.Packet p;
        while ((p = link.in.poll()) != null) {
            try {
                if (Protocol.type(p.data()) != Protocol.BEACON) {
                    continue;
                }
                InetAddress a = ((InetSocketAddress) p.from()).getAddress();
                Found f = null;
                for (Found x : found) {
                    if (x.addr.equals(a)) {
                        f = x;
                    }
                }
                if (f == null) {
                    f = new Found();
                    f.addr = a;
                    found.add(f);
                }
                f.name = Names.pilot(Protocol.getString(p.data()));
                f.mode = p.data().get();
                f.humans = p.data().get();
                f.age = 0;
            } catch (RuntimeException e) {
                /* Malformed packet: ignore it. */
            }
        }
        for (int i = found.size() - 1; i >= 0; i--) {
            found.get(i).age += dt;
            if (found.get(i).age > 4) {
                found.remove(i);
            }
        }
    }

    public void close() {
        link.close();
    }

    public static final class Found {
        public InetAddress addr;
        public String name;
        public int mode, humans;
        public float age;
    }
}
