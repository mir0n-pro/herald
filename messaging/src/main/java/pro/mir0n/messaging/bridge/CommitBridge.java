/*
 *  Herald Messaging Framework (tm)
 *  messaging -- the bus
 *
 *  Copyright(c) 2001, 2026 mir0n&co www.mir0n.pro
 *  mailto:mir0n.the.programmer@gmail.com
 *
 *  History:
 * 12/13/2026 mir0n  v2.0.2 -- created from Esquire's AuditBusBridge: the message type and the IEventContext are
 *                   constructor arguments
 */
package pro.mir0n.messaging.bridge;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import pro.mir0n.messaging.IXRod;
import pro.mir0n.messaging.RodEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The bridge over one x-rod and one message type, on Spring's transaction synchronization. */
public final class CommitBridge implements ICommitBridge {

    private final IXRod xrod;
    private final String msgType;
    private final IEventContext context;
    private final ThreadLocal<List<Entry>> buffer = new ThreadLocal<>();

    public CommitBridge(IXRod xrod, String msgType, IEventContext context) {
        this.xrod = xrod;
        this.msgType = msgType;
        this.context = context;
    }

    @Override
    public boolean isEnabled() {
        return xrod.isEnabled();
    }

    @Override
    public void post(RodEvent.Op op, int kind, String entityId, String subId, IMappable source) {
        if (xrod.isEnabled()) {
            Map<String, Object> body = null;
            Long changeNo = null;
            if (source != null) {
                changeNo = source.getChangeNo();
                if (op != RodEvent.Op.DELETE) {
                    body = new HashMap<>();
                    source.fillMap(body);
                }
            }
            post(op, kind, entityId, subId, body, changeNo);
        }
    }

    @Override
    public void post(RodEvent.Op op, int kind, String entityId, String subId, Map<String, Object> body, Long changeNo) {
        if (xrod.isEnabled()) {
            Entry entry = new Entry(op, kind, entityId, subId, eventBody(op, body), changeNo);
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                List<Entry> entries = buffer.get();
                if (entries == null) {
                    entries = new ArrayList<>();
                    buffer.set(entries);
                    TransactionSynchronizationManager.registerSynchronization(new SendAfterCommit());
                }
                entries.add(entry);
            } else {
                send(List.of(entry));
            }
        }
    }

    private static Map<String, Object> eventBody(RodEvent.Op op, Map<String, Object> body) {
        Map<String, Object> ret = Map.of();
        if (op != RodEvent.Op.DELETE && body != null) {
            ret = body;
        }
        return ret;
    }

    private void send(List<Entry> entries) {
        //xxx: one time and one set of ids for the whole transaction
        long actionTime = System.currentTimeMillis();
        String correlationId = context.correlationId();
        String requestId = context.requestId();
        String uid = context.uid();
        for (Entry e : entries) {
            xrod.transmit(new RodEvent(e.op(), e.kind(), e.entityId(), e.subId(), e.changeNo(), actionTime,
                    correlationId, requestId, uid, null, msgType, e.body()));
        }
    }

    private record Entry(RodEvent.Op op, int kind, String entityId, String subId, Map<String, Object> body,
                         Long changeNo) { }

    private final class SendAfterCommit implements TransactionSynchronization {

        @Override
        public void afterCommit() {
            List<Entry> entries = buffer.get();
            if (entries != null) {
                send(entries);
            }
        }

        //xxx: also after a rollback: the thread goes back to a pool, and the next transaction must start empty
        @Override
        public void afterCompletion(int status) {
            buffer.remove();
        }
    }
}
