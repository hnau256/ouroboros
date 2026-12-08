package org.hnau.bagent.dialog.api

import ai.koog.agents.core.tools.ToolRegistry

typealias DialogTools = ToolRegistry

val EmptyDialogTools: DialogTools
    get() = ToolRegistry.EMPTY
