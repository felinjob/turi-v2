package com.example.ecs

/**
 * Zero-allocation pre-allocated ring buffer implementing the strict Markov Blanket.
 * All external inputs (touch, toys, food, Android sensors, presence) MUST enter through this queue
 * and NEVER mutate internal physiological or neural state directly.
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
