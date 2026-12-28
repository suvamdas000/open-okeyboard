package org.openokeyboard.input

sealed interface EditOp {
    data class Insert(val text: String) : EditOp
    data class Delete(val text: String) : EditOp
    data class Replace(val oldText: String, val newText: String) : EditOp
}

class UndoBuffer(private val maxEntries: Int = 64) {
    private val undoStack = ArrayDeque<EditOp>()
    private val redoStack = ArrayDeque<EditOp>()

    fun record(op: EditOp) {
        undoStack.addLast(op)
        while (undoStack.size > maxEntries) undoStack.removeFirst()
        redoStack.clear()
    }

    fun popUndo(): EditOp? {
        if (undoStack.isEmpty()) return null
        val op = undoStack.removeLast()
        redoStack.addLast(op)
        return op
    }

    fun popRedo(): EditOp? {
        if (redoStack.isEmpty()) return null
        val op = redoStack.removeLast()
        undoStack.addLast(op)
        return op
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()
}
