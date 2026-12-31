package io.github.lionblaze55.cobaltwing.net;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/** A UDP socket with a background reader. Packets are handled on the game thread. */
public final class Link {
    /** Test hook: fraction of incoming packets to drop. */
    public static volatile float testDropRate = 0;

    /** Test hook: how many packets all links have taken in so far. */
    public static final AtomicInteger testArrived = new AtomicInteger();

    final DatagramSocket sock;
    final ConcurrentLinkedQueue<Packet> in = new ConcurrentLinkedQueue<>();
    final Random dropRng = new Random();
    volatile boolean open = true;

    Link(int port) throws IOException {
        sock = port > 0 ? new DatagramSocket(null) : new DatagramSocket();
        if (port > 0) {
            sock.setReuseAddress(true);
            sock.bind(new InetSocketAddress(port));
        }
        sock.setBroadcast(true);
        Thread t = new Thread(this::read, "cw-net");
        t.setDaemon(true);
        t.start();
    }

    /** Runs on a thread of its own and puts what comes in into the queue. */
    private void read() {
        byte[] buf = new byte[2048];
        while (open) {
            try {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                sock.receive(p);
                if (testDropRate > 0 && dropRng.nextFloat() < testDropRate) {
                    continue;
                }
                if (in.size() > 512) {
                    in.poll();
                }
                in.add(new Packet(p.getSocketAddress(), ByteBuffer.wrap(Arrays.copyOf(p.getData(), p.getLength()))));
                testArrived.incrementAndGet();
            } catch (IOException e) {
                if (!open) {
                    return;
                }
            }
        }
    }

    void send(ByteBuffer b, SocketAddress to) {
        try {
            sock.send(new DatagramPacket(b.array(), b.position(), to));
        } catch (IOException | RuntimeException e) {
            /* Link hiccup: UDP is best effort. */
        }
    }

    void close() {
        open = false;
        sock.close();
    }

    /** One packet, and who sent it. */
    record Packet(SocketAddress from, ByteBuffer data) {}
}
