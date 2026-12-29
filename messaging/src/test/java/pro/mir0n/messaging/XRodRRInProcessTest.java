package pro.mir0n.messaging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import pro.mir0n.messaging.catalog.Role;
import pro.mir0n.messaging.transport.TransportHealth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** The CLIENT and the SERVER of one R&R leg in one process, built by the facade as a service builds it. */
class XRodRRInProcessTest {

    private static final String KEY = "rr-bus";

    private MessagingBus bus;
    private IXRod client;
    private IXRod server;

    @BeforeEach
    void open() {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("spring.application.name", "test-svc");
        env.setProperty("herald." + KEY + ".messaging-bus.bus-id", "rr-in");
        env.setProperty("herald." + KEY + ".messaging-bus.slot-id", "one");
        env.setProperty("herald." + KEY + ".messaging-bus.role", "SERVER");
        env.setProperty("herald.messaging-bus[0].bus-id", "rr-in");
        env.setProperty("herald.messaging-bus[0].slots[0].slot-id", "one");
        env.setProperty("herald.messaging-bus[0].slots[0].x-rod.rod-class", "XRodRRInProcess");
        bus = new MessagingBus();
        bus.init(env, new String[]{KEY});
        client = bus.getXRod(KEY, Role.CLIENT);
        server = bus.getXRod(KEY, Role.SERVER);
    }

    @AfterEach
    void close() {
        bus.close();
    }

    private static RodEvent event(String id, String msgType) {
        return new RodEvent(RodEvent.Op.UPDATE, 1, id, null, null, System.currentTimeMillis(),
                "cid-" + id, "rid-" + id, null, null, msgType, Map.of());
    }

    @Test
    @DisplayName("a request reaches the server, and its answer reaches the client")
    void requestAndAnswer() throws Exception {
        List<RodEvent> answers = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch done = new CountDownLatch(1);
        client.setWorker(e -> {
            answers.add(e);
            done.countDown();
        });
        server.setWorker(e -> server.transmit(event(e.entityId(), BusConstants.MSG_TYPE_RESPONSE)));
        bus.start();

        client.transmit(event("1", BusConstants.MSG_TYPE_REQUEST));

        assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(answers).hasSize(1);
        assertThat(answers.get(0).msgType()).isEqualTo(BusConstants.MSG_TYPE_RESPONSE);
        assertThat(answers.get(0).requestId()).isEqualTo("rid-1");
    }

    @Test
    @DisplayName("the requests are served one by one, in the order they were sent")
    void order() throws Exception {
        int count = 500;
        List<String> served = Collections.synchronizedList(new ArrayList<>());
        List<String> threads = Collections.synchronizedList(new ArrayList<>());
        List<String> sent = new ArrayList<>();
        CountDownLatch done = new CountDownLatch(count);
        server.setWorker(e -> {
            served.add(e.entityId());
            threads.add(Thread.currentThread().getName());
            done.countDown();
        });
        bus.start();
        for (int i = 0; i < count; i++) {
            sent.add("" + i);
            client.transmit(event("" + i, BusConstants.MSG_TYPE_REQUEST));
        }

        assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
        assertThat(served).isEqualTo(sent);
        assertThat(threads.stream().distinct().count()).isEqualTo(1);
    }

    @Test
    @DisplayName("a failed request does not stop the next one")
    void failure() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        server.setWorker(e -> {
            if ("bad".equals(e.entityId())) {
                throw new IllegalStateException("boom");
            }
            done.countDown();
        });
        bus.start();
        client.transmit(event("bad", BusConstants.MSG_TYPE_REQUEST));
        client.transmit(event("good", BusConstants.MSG_TYPE_REQUEST));

        assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
    }

    @Test
    @DisplayName("an answer without a client worker is dropped, the probe with null is quiet, and the leg is UP")
    void quietCases() {
        bus.start();
        server.transmit(event("1", BusConstants.MSG_TYPE_RESPONSE));
        server.transmit(null);
        client.transmit(null);

        assertThat(server.health()).isEqualTo(TransportHealth.UP);
        assertThat(client).isSameAs(bus.getXRod(KEY));
        assertThat(server.rodId()).isEqualTo(client.rodId());
    }

    @Test
    @DisplayName("a rod that runs one end is its own end for any role")
    void anyOtherRodIsItsOwnEnd() {
        IXRod rod = new pro.mir0n.messaging.xrod.impl.XRodDisabled();
        assertThat(rod.end(Role.CLIENT)).isSameAs(rod);
        assertThat(rod.end(Role.SERVER)).isSameAs(rod);
    }
}
