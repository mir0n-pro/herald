/*
 *  Herald Messaging Framework (tm)
 *  messaging -- the bus, tests
 *
 *  Copyright(c) 2001, 2026 mir0n&co www.mir0n.pro
 *  mailto:mir0n.the.programmer@gmail.com
 */
package pro.mir0n.messaging.xrod;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import pro.mir0n.messaging.CapturingTransportProvider;
import pro.mir0n.messaging.catalog.Role;
import pro.mir0n.messaging.catalog.XRodParams;
import pro.mir0n.messaging.xrod.impl.XRod;
import pro.mir0n.messaging.xrod.impl.XRodRR;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Subscription mechanics on a single-node (broadcast) CLIENT rod: the selector applied to the receive consumer
 *  is the caller's subscription ALONE (own-exclusion is the transport's noLocal, NOT folded in here), and the
 *  consumer is re-opened ONLY when the selector actually changes. A CLIENT over a both-legs transport runs both
 *  legs on one shared connection, so the consumer is opened via openConsumerOn. */
class XRodSubscriptionSelectorTest {

    private static final String CAPTURING = "pro.mir0n.messaging.CapturingTransportProvider";

    private static XRodParams leg() {
        Map<String, Object> wire = Map.of("provider", CAPTURING, "endpoint", "x://h", "destination", "s");
        Map<String, Object> raw  = Map.of("transport", wire);
        return XRodParams.from(raw).withBus("test-bus", "test-slot", "test.0");
    }

    @Test
    void subscription_isAppliedAlone_andSharesTheConnection() {
        CapturingTransportProvider.reset();
        XRod rod = new XRod();
        rod.configure(leg(), Role.CLIENT, new ObjectMapper());
        rod.init("rx", null);   // CLIENT over a both-legs transport -> the consumer shares the publisher's connection
        assertThat(CapturingTransportProvider.openConsumerOnCount.get()).isEqualTo(1);   // opened via openConsumerOn (shared)
        assertThat(CapturingTransportProvider.openConsumerCount.get()).isZero();         // never a separate-connection open
        assertThat(CapturingTransportProvider.lastConsume.selector()).isNull();          // base selector (broadcast = null)

        rod.setWorker("EventType = 'I'", e -> { });            // selector changes -> re-open
        assertThat(CapturingTransportProvider.openConsumerOnCount.get()).isEqualTo(2);
        assertThat(CapturingTransportProvider.lastConsume.selector()).isEqualTo("EventType = 'I'");  // the caller's predicate ALONE
        rod.shutdown();
    }

    @Test
    void unchangedSubscription_doesNotRecreateTheConsumer() {
        CapturingTransportProvider.reset();
        XRod rod = new XRod();
        rod.configure(leg(), Role.CLIENT, new ObjectMapper());
        rod.init("rx", null);
        assertThat(CapturingTransportProvider.openConsumerOnCount.get()).isEqualTo(1);

        rod.setWorker(null, e -> { });   // null subscription == the base selector -> nothing changes
        assertThat(CapturingTransportProvider.openConsumerOnCount.get()).isEqualTo(1);   // NOT re-opened -- worker just attached
        assertThat(CapturingTransportProvider.lastConsume.selector()).isNull();
        rod.shutdown();
    }

    @Test
    void server_narrowsItsSlot_andStillTakesTheTestRequest() {
        CapturingTransportProvider.reset();
        XRodRR rod = new XRodRR();
        rod.configure(leg(), Role.SERVER, new ObjectMapper());
        rod.init("rr", null);
        assertThat(CapturingTransportProvider.lastConsume.selector()).isEqualTo("SlotID = 'test-slot'");

        rod.setWorker("EntityKind = 1 OR EntityKind = 2", e -> { });
        assertThat(CapturingTransportProvider.lastConsume.selector())
                .isEqualTo("SlotID = 'test-slot' AND ((EntityKind = 1 OR EntityKind = 2) OR MsgType = '1')");
        rod.shutdown();
    }

    @Test
    void server_withoutSubscription_keepsTheWholeSlot() {
        CapturingTransportProvider.reset();
        XRodRR rod = new XRodRR();
        rod.configure(leg(), Role.SERVER, new ObjectMapper());
        rod.init("rr", null);
        int opened = CapturingTransportProvider.openConsumerCount.get();

        rod.setWorker(null, e -> { });
        assertThat(CapturingTransportProvider.openConsumerCount.get()).isEqualTo(opened);
        assertThat(CapturingTransportProvider.lastConsume.selector()).isEqualTo("SlotID = 'test-slot'");
        rod.shutdown();
    }

    @Test
    void client_ignoresTheSubscription() {
        CapturingTransportProvider.reset();
        XRodRR rod = new XRodRR();
        rod.configure(leg(), Role.CLIENT, new ObjectMapper());
        rod.init("rr", null);

        rod.setWorker("EntityKind = 1", e -> { });
        assertThat(CapturingTransportProvider.lastConsume.selector()).isEqualTo("RodID = 'test.0'");
        rod.shutdown();
    }
}
