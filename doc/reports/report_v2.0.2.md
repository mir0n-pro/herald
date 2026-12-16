# Release Report: v2.0.1 → HEAD

**Repo:** `herald/develop`  
**Top commit:** `61f8fcc`

---

## Release Notes

### doc/release_notes.txt


**v2.0.2-2612.1400**  v2.0.2 -- a keep's SQL from several jars; the commit bridge  
&nbsp;: Feature:     the SQL of one keep can come from several jars; all files of the same name are read as one set  
&nbsp;: Feature:     the SQL files are read at start; the same statement key in two files stops the start  
&nbsp;: Feature:     the commit bridge: a service sends one event per changed row, after its transaction commits  
&nbsp;: Doc:         doc\Herald.MessagingBus.md  
&nbsp;                 doc\Herald.MessagingBus.ContinuingDev.md  
&nbsp;   Components:   dataKeep,  
&nbsp;                 messaging  

**v2.0.2-2612.0919**  v2.0.2 -- a rod-id per slot; the retry meters by slot  
&nbsp;: Feature:     the default rod-id names the slot too: ..  
&nbsp;: Feature:     the send retry meters (the backoff and the dropped messages) are tagged with the slot  
&nbsp;: Doc:         README.md  
&nbsp;                 doc\Herald.MessagingBus.md  
&nbsp;                 doc\Herald.MessagingBus.ContinuingDev.md  
&nbsp;   Components:   messaging  

---

## Code Changes

### dataKeep/src/main/java/pro/mir0n/dataKeep/changes.txt


**12/14/2026** mir0n  v2.0.2 -- a keep's SQL from several jars; the commit bridge  
**keep.KeepApplier**  
&nbsp;- v2.0.2 -- the constructor reads the SQL files of its dialect before it builds the pool  
**keep.KeepSqlStore**  
&nbsp;- v2.0.2 -- reads every META-INF//.xml on the classpath as one set; a key found twice fails the  
&nbsp;   load, the key and both files in the message; read(dialect) added  

### messaging/src/main/java/pro/mir0n/messaging/changes.txt


**12/14/2026** mir0n  v2.0.2 -- a keep's SQL from several jars; the commit bridge  
bridge.ICommitBridge  (new)  
&nbsp;- v2.0.2 -- created: isEnabled(), post() with an IMappable or with a ready body and a change number  
bridge.CommitBridge  (new)  
&nbsp;- v2.0.2 -- created from Esquire's AuditBusBridge: the message type and the IEventContext are constructor arguments  
bridge.IMappable  (new)  
&nbsp;- v2.0.2 -- created: fillMap(), getChangeNo() (from Esquire's common backend.jpa)  
bridge.IEventContext  (new)  
&nbsp;- v2.0.2 -- created: correlationId(), requestId(), uid()  

**12/09/2026** mir0n  v2.0.2 -- a rod-id per slot; the retry meters by slot  
MessagingBus  
&nbsp;- v2.0.2 -- the default rod-id is .. (rodIdDefault(slotId))  
**o11y.IRodMeters**  
&nbsp;- v2.0.2 -- retryBackoff(busId, slotId, backoffMs) and retryDropped(busId, slotId, msgType):  
&nbsp;   tagged with slot; NOOP alongside  
**o11y.IRodObserver**  
&nbsp;- v2.0.2 -- retryBackoff / retryDropped take the slot id, forwarded to the meters and to  
&nbsp;   IRodMeters.NOOP  
**xrod.impl.sublayer.SendRetrySublayer**  
&nbsp;- v2.0.2 -- retryBackoff and retryDropped pass the leg's slot id  

---

## Commits

```

-- 2026-12-14 | commit: 61f8fcc | mir0n.the.programmer | v2.0.2 -- a keep's SQL from several jars; the commit bridge --
M	README.md
M	dataKeep/src/main/java/pro/mir0n/dataKeep/changes.txt
M	dataKeep/src/main/java/pro/mir0n/dataKeep/keep/KeepApplier.java
M	dataKeep/src/main/java/pro/mir0n/dataKeep/keep/KeepSqlStore.java
M	dataKeep/src/main/java/pro/mir0n/dataKeep/keep/XRodInProcessKeep.java
A	dataKeep/src/test/java/pro/mir0n/dataKeep/keep/KeepSqlStoreTest.java
A	dataKeep/src/test/resources/META-INF/twice/postgres.xml
M	doc/Herald.MessagingBus.ContinuingDev.md
M	doc/Herald.MessagingBus.md
A	doc/logo/herald-keep.svg
M	doc/release_notes.txt
M	messaging/pom.xml
A	messaging/src/main/java/pro/mir0n/messaging/bridge/CommitBridge.java
A	messaging/src/main/java/pro/mir0n/messaging/bridge/ICommitBridge.java
A	messaging/src/main/java/pro/mir0n/messaging/bridge/IEventContext.java
A	messaging/src/main/java/pro/mir0n/messaging/bridge/IMappable.java
M	messaging/src/main/java/pro/mir0n/messaging/changes.txt
A	messaging/src/test/java/pro/mir0n/messaging/bridge/CommitBridgeTest.java
 18 files changed, 723 insertions(+), 26 deletions(-)

-- 2026-12-09 | commit: 2e89dc6 | mir0n.the.programmer |  v2.0.2 -- a rod-id per slot; the retry meters by slot --
M	.gitignore
M	README.md
M	dataKeep/pom.xml
M	doc/Herald.MessagingBus.ContinuingDev.md
M	doc/Herald.MessagingBus.md
D	doc/logo/herald.3.svg
D	doc/logo/herald.5.png
M	doc/logo/herald.5.svg
M	doc/logo/herald.svg
D	doc/logo/messaging.svg
M	doc/release_notes.txt
M	messaging/pom.xml
M	messaging/src/main/java/pro/mir0n/messaging/IXRod.java
M	messaging/src/main/java/pro/mir0n/messaging/MessagingBus.java
M	messaging/src/main/java/pro/mir0n/messaging/catalog/XRodParams.java
M	messaging/src/main/java/pro/mir0n/messaging/changes.txt
M	messaging/src/main/java/pro/mir0n/messaging/o11y/IRodMeters.java
M	messaging/src/main/java/pro/mir0n/messaging/o11y/IRodObserver.java
M	messaging/src/main/java/pro/mir0n/messaging/xrod/impl/sublayer/SendRetrySublayer.java
M	messaging/src/test/java/pro/mir0n/messaging/MessagingBusTest.java
M	messaging/src/test/java/pro/mir0n/messaging/o11y/RodObserverHolderTest.java
M	messaging/src/test/java/pro/mir0n/messaging/xrod/XRodSendFailureTest.java
M	pom.xml
M	tp-activemq/pom.xml
M	tp-kafka/pom.xml
M	tp-kinesis/pom.xml
M	tp-redis/pom.xml
M	tp-sqns/pom.xml
 28 files changed, 195 insertions(+), 177 deletions(-)
```

---

## Files Modified

```
M	.gitignore
M	README.md
M	dataKeep/pom.xml
M	dataKeep/src/main/java/pro/mir0n/dataKeep/changes.txt
M	dataKeep/src/main/java/pro/mir0n/dataKeep/keep/KeepApplier.java
M	dataKeep/src/main/java/pro/mir0n/dataKeep/keep/KeepSqlStore.java
M	dataKeep/src/main/java/pro/mir0n/dataKeep/keep/XRodInProcessKeep.java
A	dataKeep/src/test/java/pro/mir0n/dataKeep/keep/KeepSqlStoreTest.java
A	dataKeep/src/test/resources/META-INF/twice/postgres.xml
M	doc/Herald.MessagingBus.ContinuingDev.md
M	doc/Herald.MessagingBus.md
A	doc/logo/herald-keep.svg
D	doc/logo/herald.3.svg
D	doc/logo/herald.5.png
M	doc/logo/herald.5.svg
M	doc/logo/herald.svg
D	doc/logo/messaging.svg
M	doc/release_notes.txt
M	messaging/pom.xml
M	messaging/src/main/java/pro/mir0n/messaging/IXRod.java
M	messaging/src/main/java/pro/mir0n/messaging/MessagingBus.java
A	messaging/src/main/java/pro/mir0n/messaging/bridge/CommitBridge.java
A	messaging/src/main/java/pro/mir0n/messaging/bridge/ICommitBridge.java
A	messaging/src/main/java/pro/mir0n/messaging/bridge/IEventContext.java
A	messaging/src/main/java/pro/mir0n/messaging/bridge/IMappable.java
M	messaging/src/main/java/pro/mir0n/messaging/catalog/XRodParams.java
M	messaging/src/main/java/pro/mir0n/messaging/changes.txt
M	messaging/src/main/java/pro/mir0n/messaging/o11y/IRodMeters.java
M	messaging/src/main/java/pro/mir0n/messaging/o11y/IRodObserver.java
M	messaging/src/main/java/pro/mir0n/messaging/xrod/impl/sublayer/SendRetrySublayer.java
M	messaging/src/test/java/pro/mir0n/messaging/MessagingBusTest.java
A	messaging/src/test/java/pro/mir0n/messaging/bridge/CommitBridgeTest.java
M	messaging/src/test/java/pro/mir0n/messaging/o11y/RodObserverHolderTest.java
M	messaging/src/test/java/pro/mir0n/messaging/xrod/XRodSendFailureTest.java
M	pom.xml
M	tp-activemq/pom.xml
M	tp-kafka/pom.xml
M	tp-kinesis/pom.xml
M	tp-redis/pom.xml
M	tp-sqns/pom.xml
 40 files changed, 918 insertions(+), 203 deletions(-)
```

---

*From `v2.0.1` till `HEAD`*
