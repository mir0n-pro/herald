/*
 *  Herald Messaging Framework (tm)
 *  messaging -- the bus
 *
 *  Copyright(c) 2001, 2026 mir0n&co www.mir0n.pro
 *  mailto:mir0n.the.programmer@gmail.com
 *
 *  History:
 * 12/13/2026 mir0n  v2.0.2 -- created: fillMap(), getChangeNo() (from Esquire's common backend.jpa)
 */
package pro.mir0n.messaging.bridge;

import java.util.Map;

/** A changed row that gives its fields and its change number to an event. */
public interface IMappable {

    /** Puts the row's data fields into the map, keyed by property name. The change number is not one of them. */
    void fillMap(Map<String, Object> body);

    /** The row's change number, {@code null} when it has none. It goes to the event header, so a DELETE has it too. */
    default Long getChangeNo() {
        return null;
    }
}
