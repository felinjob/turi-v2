package com.example.ecs

/**
 * Zero-allocation pre-allocated ring buffer implementing the strict Markov Blanket.
 * All external inputs (touch, toys, food, Android sensors, presence, QBN field protocols)
 * MUST enter through this queue and NEVER mutate internal physiological or neural state directly.
 */
class SensoryRingBuffer(private val capacity: Int = 128) {
    private val types = IntArray(capacity)
    private val paramA = FloatArray(capacity)
    private val paramB = FloatArray(capacity)
    private val paramC = FloatArray(capacity)
    private val textPayload = Array(capacity) { "" }

    private var head = 0
    private var tail = 0
    private var count = 0

    @Volatile
    var totalEnqueued: Long = 0L
        private set

    @Synchronized
    fun enqueue(
        type: Int,
        a: Float = 0f,
        b: Float = 0f,
        c: Float = 0f,
        text: String = ""
    ): Boolean {
        if (count == capacity) {
            // Overwrite oldest event to guarantee non-blocking zero allocation
            head = (head + 1) % capacity
            count--
        }
        types[tail] = type
        paramA[tail] = a
        paramB[tail] = b
        paramC[tail] = c
        textPayload[tail] = text
        tail = (tail + 1) % capacity
        count++
        totalEnqueued++
        return true
    }

    @Synchronized
    fun enqueuePrimitive(
        type: Int,
        a: Float = 0f,
        b: Float = 0f,
        c: Float = 0f
    ): Boolean {
        if (count == capacity) {
            head = (head + 1) % capacity
            count--
        }
        types[tail] = type
        paramA[tail] = a
        paramB[tail] = b
        paramC[tail] = c
        textPayload[tail] = ""
        tail = (tail + 1) % capacity
        count++
        totalEnqueued++
        return true
    }

    @Synchronized
    fun drainInto(consumer: (type: Int, a: Float, b: Float, c: Float, text: String) -> Unit): Int {
        var drained = 0
        while (count > 0) {
            val t = types[head]
            val a = paramA[head]
            val b = paramB[head]
            val c = paramC[head]
            val txt = textPayload[head]
            textPayload[head] = ""
            head = (head + 1) % capacity
            count--
            drained++
            consumer(t, a, b, c, txt)
        }
        return drained
    }

    @Synchronized
    fun pendingCount(): Int = count

    @Synchronized
    fun debugPointers(): Int = (head shl 16) or (tail and 0xFFFF)
}

/**
 * Primitive zero-allocation ring buffer bridging the 15 Hz ECS simulation to the
 * asynchronous 6-Layer Emergent Narrative Engine (CausalChroniclerProcessor).
 * Only quantized boundary crossings (never continuous ticks) are emitted here.
 */
class ChronicleEventBuffer(private val capacity: Int = 64) {
    private val ticks = LongArray(capacity)
    private val epochsMs = LongArray(capacity)
    private val eventCodes = IntArray(capacity)
    private val intensities = FloatArray(capacity)
    private val auxInts = IntArray(capacity)
    private val auxFloats = FloatArray(capacity)
    private val tagMasks = IntArray(capacity)

    private var head = 0
    private var tail = 0
    private var count = 0

    @Volatile
    var totalEmitted: Long = 0L
        private set

    @Synchronized
    fun push(
        tick: Long,
        epochMs: Long,
        eventCode: Int,
        intensity: Float,
        auxInt: Int = 0,
        auxFloat: Float = 0f,
        tagMask: Int = 0
    ) {
        if (count == capacity) {
            head = (head + 1) % capacity
            count--
        }
        ticks[tail] = tick
        epochsMs[tail] = epochMs
        eventCodes[tail] = eventCode
        intensities[tail] = intensity
        auxInts[tail] = auxInt
        auxFloats[tail] = auxFloat
        tagMasks[tail] = tagMask
        tail = (tail + 1) % capacity
        count++
        totalEmitted++
    }

    @Synchronized
    fun drainInto(
        consumer: (
            tick: Long,
            epochMs: Long,
            eventCode: Int,
            intensity: Float,
            auxInt: Int,
            auxFloat: Float,
            tagMask: Int
        ) -> Unit
    ): Int {
        var drained = 0
        while (count > 0) {
            val tk = ticks[head]
            val ep = epochsMs[head]
            val code = eventCodes[head]
            val mag = intensities[head]
            val ai = auxInts[head]
            val af = auxFloats[head]
            val tags = tagMasks[head]
            head = (head + 1) % capacity
            count--
            drained++
            consumer(tk, ep, code, mag, ai, af, tags)
        }
        return drained
    }

    @Synchronized
    fun pendingCount(): Int = count
}

/**
 * Compact in-memory Event Journal (RAM-only ring buffer) tracking deltas during active session
 * so Room / SQLite flash memory is only written on destructive lifecycle events (onPause/onStop/BatteryLow).
 */
class RamEventJournal(private val capacity: Int = 256) {
    val timestamps = LongArray(capacity)
    val codes = IntArray(capacity)
    val magnitudes = FloatArray(capacity)
    var writeCursor = 0
        private set
    var totalRecorded = 0
        private set

    fun record(code: Int, magnitude: Float, nowMs: Long = System.currentTimeMillis()) {
        timestamps[writeCursor] = nowMs
        codes[writeCursor] = code
        magnitudes[writeCursor] = magnitude
        writeCursor = (writeCursor + 1) % capacity
        totalRecorded++
    }

    fun clear() {
        writeCursor = 0
        totalRecorded = 0
    }
}
