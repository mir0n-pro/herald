/*
 *  Herald Messaging Framework (tm)
 *  messaging -- the bus
 *
 *  Copyright(c) 2001, 2026 mir0n&co www.mir0n.pro
 *  mailto:mir0n.the.programmer@gmail.com
 *
 *  History:
 * 12/13/2026 mir0n  v2.0.2 -- created: isEnabled(), post() with an IMappable or with a ready body and a change
 *                   number
 */
package pro.mir0n.messaging.bridge;

import pro.mir0n.messaging.RodEvent;

import java.util.Map;

/**
 * Sends one event per changed row, after the caller's transaction has committed. When the transaction is rolled back,
 * nothing is sent. With no active transaction the event is sent at once.
 * <p>A separate transaction started inside another one (REQUIRES_NEW) is not supported: its changes can go out with
 * the outer transaction, even when the inner one was rolled back.
 */
public interface ICommitBridge {

    /** False when the bus leg is off. {@code post} does nothing then; a caller asks to save the work before it. */
    boolean isEnabled();

    /** The body and the change number come from {@code source}. Pass it on a DELETE too: the number is still needed. */
    void post(RodEvent.Op op, int kind, String entityId, String subId, IMappable source);

    /** The same with a ready body. A DELETE is sent with an empty body, whatever is passed. */
    void post(RodEvent.Op op, int kind, String entityId, String subId, Map<String, Object> body, Long changeNo);
}
