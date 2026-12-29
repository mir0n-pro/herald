package pro.mir0n.tp.activemq;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.activemq.broker.BrokerService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pro.mir0n.messaging.BusConstants;
import pro.mir0n.messaging.RodEvent;
import pro.mir0n.messaging.catalog.Role;
import pro.mir0n.messaging.catalog.XRodParams;
import pro.mir0n.messaging.transport.TransportHealth;
import pro.mir0n.messaging.xrod.impl.XRodRR;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/** Two R&R servers on one slot, each with its own subscription, against a real broker. */
class SharedSlotIntegrationTest {

    private static final ObjectMapper OM = new ObjectMapper();

    private static BrokerService broker;
    private static String url;

    @BeforeAll
    static void startBroker() throws Exception {
        broker = new BrokerService();
        broker.setPersistent(false);
        broker.setUseJmx(false);
        broker.setBrokerName("tpAmqSharedSlotTest");
        broker.addConnector("tcp://localhost:0");
        broker.start();
        broker.waitUntilStarted();
        url = broker.getTransportConnectors().get(0).getPublishableConnectString();
    }

    @AfterAll
    static void stopBroker() throws Exception {
        if (broker != null) {
            broker.stop();
            broker.waitUntilStopped();
        }
    }

    private static XRodRR rod(String rodId, Role role) {
        Map<String, Object> transport = Map.of(
                "provider", TransportProvider.class.getName(),
                "endpoint", url,
                "request-node", "request",
                "response-node", "response",
                "nodes.0", Map.of("node-id", "request", "destination", "test.rr.request"),
                "nodes.1", Map.of("node-id", "response", "destination", "test.rr.response"));
        XRodParams params = XRodParams.from(Map.of("transport", transport, "alive", true, "heartbeat-interval", 1))
                .withBus("test-bus", "shared", rodId);
        XRodRR ret = new XRodRR();
        ret.configure(params, role, OM);
        ret.init(rodId, null);
        return ret;
    }

    private static RodEvent request(int kind) {
        return new RodEvent(RodEvent.Op.UPDATE, kind, "id-" + kind, null, null, 0L, "c-" + kind, "r-" + kind,
                null, null, BusConstants.MSG_TYPE_REQUEST, Map.of());
    }

    @Test
    void eachServerTakesItsOwnRequests_andAnswersTheTestRequest() throws Exception {
        List<Integer> first = new CopyOnWriteArrayList<>();
        List<Integer> second = new CopyOnWriteArrayList<>();
        XRodRR one = rod("one.0", Role.SERVER);
        XRodRR two = rod("two.0", Role.SERVER);
        XRodRR client = rod("client.0", Role.CLIENT);
        one.setWorker("EntityKind = 1", e -> first.add(e.kind()));
        two.setWorker("EntityKind = 2 OR EntityKind = 3", e -> second.add(e.kind()));
        client.setWorker(e -> { });
        one.start();
        two.start();
        client.start();
        Thread.sleep(600);

        for (int i = 0; i < 5; i++) {
            client.transmit(request(1));
            client.transmit(request(2));
            client.transmit(request(3));
        }

        long until = System.currentTimeMillis() + 15000;
        while (System.currentTimeMillis() < until && first.size() + second.size() < 15) {
            Thread.sleep(50);
        }
        assertThat(first).hasSize(5).containsOnly(1);
        assertThat(second).hasSize(10).containsOnly(2, 3);

        // idle for longer than the alive timeout (3 s): a server that gets no TestRequest reads DOWN here
        for (int i = 0; i < 6; i++) {
            one.idle();
            two.idle();
            client.idle();
            Thread.sleep(1000);
        }
        assertThat(one.health()).isNotEqualTo(TransportHealth.DOWN);
        assertThat(two.health()).isNotEqualTo(TransportHealth.DOWN);

        client.shutdown();
        one.shutdown();
        two.shutdown();
    }
}
