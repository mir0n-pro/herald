/*
 *  Herald Messaging Framework (tm)
 *  messaging -- the bus
 *
 *  Copyright(c) 2001, 2026 mir0n&co www.mir0n.pro
 *  mailto:mir0n.the.programmer@gmail.com
 *
 *  History:
 * 12/13/2026 mir0n  v2.0.2 -- created: correlationId(), requestId(), uid()
 */
package pro.mir0n.messaging.bridge;

/** The ids of the request in work on the current thread, for the header of an event. Each may be {@code null}. */
public interface IEventContext {

    String correlationId();

    String requestId();

    String uid();
}
