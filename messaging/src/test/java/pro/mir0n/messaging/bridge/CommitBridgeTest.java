package pro.mir0n.messaging.bridge;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import pro.mir0n.messaging.catalog.Role;
import pro.mir0n.messaging.catalog.XRodParams;
import pro.mir0n.messaging.IXRod;
import pro.mir0n.messaging.RodEvent;
import pro.mir0n.messaging.xrod.impl.XRodDisabled;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

class CommitBridgeTest {

    private static final String MSG_TYPE = "UX";

    private final List<RodEvent> transmitted = new CopyOnWriteArrayList<>();
    private final FakeContext context = new FakeContext();

    private static final class FakeContext implements IEventContext {
        private String correlationId;
        private String requestId;
        private String uid;

        @Override public String correlationId() { return correlationId; }
        @Override public String requestId() { return requestId; }
        @Override public String uid() { return uid; }
    }

    /** A capturing x-rod: records each {@code transmit()} so the bridge's transmit path (buffer / after-commit /
     *  ids / body build) can be asserted. The OFF case uses the real OFF rod ({@link XRodDisabled}),
     *  which the bridge detects to make {@code post()} a no-op. */
    private final class CapturingXRod implements IXRod {
        @Override public void configure(XRodParams params, Role role, ObjectMapper objectMapper) { }
        @Override public void setWorker(Consumer<RodEvent> worker) { }
        @Override public void init(String name, Logger devLog) { }
        @Override public void start() { }
        @Override public void shutdown() { }
        @Override public void transmit(RodEvent event) { transmitted.add(event); }
        @Override public void receive(RodEvent event) { }
    }

    private ICommitBridge bridge(boolean enabled) {
        return new CommitBridge(enabled ? new CapturingXRod() : new XRodDisabled(), MSG_TYPE, context);
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void fireAfterCommit() {
        for (TransactionSynchronization s : TransactionSynchronizationManager.getSynchronizations()) {
            s.afterCommit();
        }
    }

    private void fireCompletion(int status) {
        for (TransactionSynchronization s : TransactionSynchronizationManager.getSynchronizations()) {
            s.afterCompletion(status);
        }
    }

    private void inCommittedTx(Runnable body) {
        TransactionSynchronizationManager.initSynchronization();
        try {
            body.run();
            fireAfterCommit();
            fireCompletion(TransactionSynchronization.STATUS_COMMITTED);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void onePerEntity_inOneTx_allTransmittedAfterCommit() {
        ICommitBridge bridge = bridge(true);
        inCommittedTx(() -> {
            bridge.post(RodEvent.Op.CREATE, 34, "100", null, Map.of("name", "ACME"), null);
            bridge.post(RodEvent.Op.UPDATE, 992, "100", null, Map.of("first", "Ann"), null);
            bridge.post(RodEvent.Op.UPDATE, 988, "100", "55", Map.of("city", "NYC"), null);
        });
        assertThat(transmitted).hasSize(3);
        assertThat(transmitted).allMatch(e -> e.actionTime() > 0L);
        assertThat(transmitted).allMatch(e -> MSG_TYPE.equals(e.msgType()));
    }

    @Test
    void delete_hasEmptyBody() {
        ICommitBridge bridge = bridge(true);
        inCommittedTx(() -> bridge.post(RodEvent.Op.DELETE, 34, "100", null, Map.of("ignored", "x"), null));
        assertThat(transmitted).hasSize(1);
        assertThat(transmitted.get(0).op()).isEqualTo(RodEvent.Op.DELETE);
        assertThat(transmitted.get(0).body()).isEmpty();
    }

    @Test
    void buffered_nothingTransmittedBeforeCommit() {
        ICommitBridge bridge = bridge(true);
        TransactionSynchronizationManager.initSynchronization();
        try {
            bridge.post(RodEvent.Op.CREATE, 34, "100", null, Map.of("name", "ACME"), null);
            assertThat(transmitted).isEmpty();
            fireAfterCommit();
            fireCompletion(TransactionSynchronization.STATUS_COMMITTED);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        assertThat(transmitted).hasSize(1);
    }

    @Test
    void rolledBack_transmitsNothing() {
        ICommitBridge bridge = bridge(true);
        TransactionSynchronizationManager.initSynchronization();
        try {
            bridge.post(RodEvent.Op.CREATE, 34, "100", null, Map.of("name", "ACME"), null);
            fireCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        assertThat(transmitted).isEmpty();
    }

    @Test
    void oneTx_oneActionTime_andTheNextTxStartsEmpty() {
        ICommitBridge bridge = bridge(true);
        inCommittedTx(() -> {
            bridge.post(RodEvent.Op.CREATE, 34, "100", null, Map.of("name", "ACME"), null);
            bridge.post(RodEvent.Op.CREATE, 50, "101", null, Map.of("name", "A1"), null);
        });
        assertThat(transmitted).extracting(RodEvent::actionTime).containsOnly(transmitted.get(0).actionTime());
        inCommittedTx(() -> bridge.post(RodEvent.Op.UPDATE, 34, "100", null, Map.of("name", "B"), null));
        assertThat(transmitted).hasSize(3);
    }

    @Test
    void disabled_post_isNoOp() {
        ICommitBridge bridge = bridge(false);
        inCommittedTx(() -> bridge.post(RodEvent.Op.CREATE, 34, "100", null, Map.of("name", "ACME"), null));
        assertThat(transmitted).isEmpty();
    }

    @Test
    void event_carriesTheIdsOfTheContext() {
        context.correlationId = "corr-1";
        context.requestId = "req-1";
        context.uid = "uid-9";
        ICommitBridge bridge = bridge(true);
        inCommittedTx(() -> bridge.post(RodEvent.Op.CREATE, 34, "100", null, Map.of("name", "ACME"), null));
        RodEvent e = transmitted.get(0);
        assertThat(e.correlationId()).isEqualTo("corr-1");
        assertThat(e.requestId()).isEqualTo("req-1");
        assertThat(e.uid()).isEqualTo("uid-9");
    }

    @Test
    void noActiveTransaction_transmitsImmediately() {
        ICommitBridge bridge = bridge(true);
        bridge.post(RodEvent.Op.UPDATE, 34, "100", null, Map.of("name", "ACME"), null);
        assertThat(transmitted).hasSize(1);
        assertThat(transmitted.get(0).op()).isEqualTo(RodEvent.Op.UPDATE);
    }

    @Test
    void post_withMappable_buildsBodyViaFillMap() {
        ICommitBridge bridge = bridge(true);
        CountingMappable src = new CountingMappable(Map.of("name", "ACME", "ccy", "USD"), null);
        inCommittedTx(() -> bridge.post(RodEvent.Op.UPDATE, 50, "100", null, src));
        assertThat(src.filled).isTrue();
        assertThat(transmitted).hasSize(1);
        assertThat(transmitted.get(0).body()).containsEntry("name", "ACME").containsEntry("ccy", "USD");
    }

    @Test
    void post_withMappable_onDelete_skipsFillMap_emptyBody() {
        ICommitBridge bridge = bridge(true);
        CountingMappable src = new CountingMappable(Map.of("name", "ACME"), null);
        inCommittedTx(() -> bridge.post(RodEvent.Op.DELETE, 50, "100", null, src));
        assertThat(src.filled).isFalse();
        assertThat(transmitted).hasSize(1);
        assertThat(transmitted.get(0).body()).isEmpty();
    }

    @Test
    void post_withMappable_whenDisabled_skipsFillMapAndTransmitsNothing() {
        ICommitBridge bridge = bridge(false);
        CountingMappable src = new CountingMappable(Map.of("name", "ACME"), null);
        inCommittedTx(() -> bridge.post(RodEvent.Op.UPDATE, 50, "100", null, src));
        assertThat(src.filled).isFalse();
        assertThat(transmitted).isEmpty();
    }

    @Test
    void post_noSource_delete_emptyBody() {
        ICommitBridge bridge = bridge(true);
        inCommittedTx(() -> bridge.post(RodEvent.Op.DELETE, 50, "100", null, null));
        assertThat(transmitted).hasSize(1);
        assertThat(transmitted.get(0).op()).isEqualTo(RodEvent.Op.DELETE);
        assertThat(transmitted.get(0).body()).isEmpty();
    }

    @Test
    void post_withMappable_carriesTheSourceChangeNumberOnTheHeader() {
        ICommitBridge bridge = bridge(true);
        CountingMappable src = new CountingMappable(Map.of("name", "ACME"), 7L);
        inCommittedTx(() -> bridge.post(RodEvent.Op.UPDATE, 50, "100", null, src));
        assertThat(transmitted.get(0).changeNo()).isEqualTo(7L);
        // the number rides the HEADER, never the body -- a DELETE has no body to put it in
        assertThat(transmitted.get(0).body()).doesNotContainKey("changeNo");
    }

    @Test
    void post_withMappable_onDelete_carriesWhateverTheRowHolds() {
        // The bridge does NOT compute a delete's number any more -- the CALLER bumps the row once and every
        // reporter reads it off that object. Two computations of one value is how they drift apart.
        ICommitBridge bridge = bridge(true);
        CountingMappable src = new CountingMappable(Map.of("name", "ACME"), 8L);   // caller already bumped 7 -> 8
        inCommittedTx(() -> bridge.post(RodEvent.Op.DELETE, 50, "100", null, src));
        assertThat(transmitted.get(0).changeNo()).isEqualTo(8L);
    }

    @Test
    void post_withMappable_noChangeNumber_staysAbsent() {
        ICommitBridge bridge = bridge(true);
        CountingMappable src = new CountingMappable(Map.of("name", "ACME"), null);
        inCommittedTx(() -> bridge.post(RodEvent.Op.DELETE, 50, "100", null, src));
        assertThat(transmitted.get(0).changeNo()).isNull();
    }

    @Test
    void post_immediate_withMappable_carriesTheChangeNumber() {
        // the no-transaction path builds its own event -- it must stamp the number too
        ICommitBridge bridge = bridge(true);
        bridge.post(RodEvent.Op.UPDATE, 50, "100", null, new CountingMappable(Map.of("name", "ACME"), 3L));
        assertThat(transmitted.get(0).changeNo()).isEqualTo(3L);
    }

    /** An IMappable that records whether fillMap was invoked, so the overload's guards can be asserted. */
    private static final class CountingMappable implements IMappable {
        private final Map<String, Object> data;
        private final Long changeNo;
        private boolean filled = false;

        CountingMappable(Map<String, Object> data) {
            this(data, null);
        }

        CountingMappable(Map<String, Object> data, Long changeNo) {
            this.data = data;
            this.changeNo = changeNo;
        }

        @Override
        public void fillMap(Map<String, Object> body) {
            filled = true;
            body.putAll(data);
        }

        @Override
        public Long getChangeNo() {
            return changeNo;
        }
    }
}
