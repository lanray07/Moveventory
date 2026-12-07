package com.moveventory.app.billing

class PremiumRequired : IllegalStateException("Premium access required")

object PremiumPolicy {
    const val SKU = "moveventory_premium_lifetime"
    const val FREE_ACTIVE_PROJECTS = 1
    const val FREE_BOXES = 20
    fun canCreateProject(premium: Boolean, activeProjects: Int) = premium || activeProjects < FREE_ACTIVE_PROJECTS
    fun canCreateBox(premium: Boolean, projectBoxes: Int) = premium || projectBoxes < FREE_BOXES
    // Reading, editing, deletion, basic data export and backup never depend on access.
}
