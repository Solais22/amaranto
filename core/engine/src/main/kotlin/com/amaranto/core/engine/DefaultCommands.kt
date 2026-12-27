package com.amaranto.core.engine

import com.amaranto.core.engine.daily.dailyCommands
import com.amaranto.core.engine.daily.editingExtraCommands
import com.amaranto.core.engine.clipboard.clipboardCommands
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.design.designCommands
import com.amaranto.core.engine.format.formatCommands
import com.amaranto.core.engine.insert.imageCommands
import com.amaranto.core.engine.insert.linkCommands
import com.amaranto.core.engine.insert.mergeCommands
import com.amaranto.core.engine.layout.layoutCommands
import com.amaranto.core.engine.paragraph.listCommands
import com.amaranto.core.engine.paragraph.paragraphCommands
import com.amaranto.core.engine.references.referenceCommands
import com.amaranto.core.engine.review.reviewCommands
import com.amaranto.core.engine.search.searchCommands
import com.amaranto.core.engine.selection.selectionCommands
import com.amaranto.core.engine.style.styleCommands
import com.amaranto.core.engine.table.tableCommands
import com.amaranto.core.engine.text.structureCommands
import com.amaranto.core.engine.text.textCommands

/** Comandos incluidos. Deshacer y rehacer los añade [Editor]. */
object DefaultCommands {
    fun all(): List<Command> =
        selectionCommands() + textCommands() + structureCommands() + clipboardCommands() + dailyCommands() +
            editingExtraCommands() + searchCommands() +
            formatCommands() + paragraphCommands() + listCommands() + styleCommands() +
            tableCommands() + imageCommands() + layoutCommands() + designCommands() + reviewCommands() +
            referenceCommands() + linkCommands() + mergeCommands()
}
