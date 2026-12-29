/*
 *  Herald Messaging Framework (tm)
 *  messaging -- the bus
 *
 *  Copyright(c) 2001, 2026 mir0n&co www.mir0n.pro
 *  mailto:mir0n.the.programmer@gmail.com
 *
 *  History:
 * 12/29/2026 mir0n  v2.0.3 -- created: the R&R x-rod of one process: an in-memory queue in place of the broker, a
 *                   CLIENT end and a SERVER end
 */
package pro.mir0n.messaging.xrod.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import pro.mir0n.messaging.IXRod;
import pro.mir0n.messaging.RodEvent;
import pro.mir0n.messaging.catalog.Role;
import pro.mir0n.messaging.catalog.XRodParams;
import pro.mir0n.messaging.transport.TransportHealth;

import java.util.function.Consumer;

/** The Request/Response x-rod of ONE process: the CLIENT and the SERVER of the leg run together, and a shared
 *  in-memory queue takes the place of the broker. The rod itself is the CLIENT end; {@link #end} gives the SERVER
 *  end. A request goes through the queue to the SERVER's worker. The answer goes straight to the CLIENT's worker,
 *  on the thread of the SERVER. One worker by default ({@code receiver-pool.size}), so the requests are served in
 *  the order they were sent. */
public class XRodRRInProcess extends XRodInProcess {

    private static final int ORDERED_POOL_SIZE = 1;

    private final IXRod serverEnd = new ServerEnd();
    private volatile Consumer<RodEvent> answerWorker;

    @Override
    public void configure(XRodParams params, Role role, ObjectMapper objectMapper) {
        super.configure(params, role, objectMapper);
        this.poolSize = params != null ? params.receiverPoolSizeOr(ORDERED_POOL_SIZE) : ORDERED_POOL_SIZE;
    }

    @Override
    public IXRod end(Role role) {
        return role == Role.SERVER ? serverEnd : this;
    }

    @Override
    public void setWorker(Consumer<RodEvent> worker) {
        this.answerWorker = worker;
    }

    private void setRequestWorker(Consumer<RodEvent> worker) {
        super.setWorker(worker);
    }

    //xxx: not through the queue: the SERVER's thread would wait for room in the queue that only it can empty
    private void answer(RodEvent event) {
        Consumer<RodEvent> w = answerWorker;
        if (event != null && w != null) {
            w.accept(event);
        }
    }

    /** The SERVER end. Its lifecycle is the rod's own, so the calls of the lifecycle do nothing here. */
    private final class ServerEnd implements IXRod {

        @Override
        public void configure(XRodParams params, Role role, ObjectMapper objectMapper) {
        }

        @Override
        public void setWorker(Consumer<RodEvent> worker) {
            setRequestWorker(worker);
        }

        @Override
        public String rodId() {
            return XRodRRInProcess.this.rodId();
        }

        @Override
        public void init(String name, Logger devLog) {
        }

        @Override
        public void start() {
        }

        @Override
        public void shutdown() {
        }

        @Override
        public TransportHealth health() {
            return XRodRRInProcess.this.health();
        }

        @Override
        public void transmit(RodEvent event) {
            answer(event);
        }

        @Override
        public void receive(RodEvent event) {
            XRodRRInProcess.this.receive(event);
        }
    }
}
