package com.moveventory.app

import com.moveventory.app.data.*
import com.moveventory.app.reports.*
import java.util.Locale
import org.junit.Test
import org.junit.Assert.*

class ReportsTest {
    private val p=Project(id="project",name="Fictional move",budget="100.00")
    private val b=Box(id="box",projectId=p.id,code="KIT-001",name="Kitchen",notes="PRIVATE_NOTES",fragile=true,openFirst=true)
    private val quote=Quote(id="quote",projectId=p.id,company="Mover",amount="70.00",currency="GBP",services="Transport")
    private val data=Snapshot(projects=listOf(p),boxes=listOf(b),items=listOf(Item(id="item",boxId=b.id,name="Mugs",quantity=4,description="PRIVATE_DESCRIPTION")),quotes=listOf(quote),
        expenses=listOf(Expense(projectId=p.id,title="Tape",amount="10.00",currency="GBP"),Expense(projectId=p.id,title="Estimate",amount="90.00",currency="GBP",estimated=true)),
        operations=Operations(properties=listOf(PropertyProfile(projectId=p.id,label="Home",address="PRIVATE_ADDRESS")),members=listOf(HouseholdMember(projectId=p.id,name="PRIVATE_MEMBER")),payments=listOf(QuotePayment(quoteId=quote.id,amount="20.00",currency="GBP"),QuotePayment(quoteId=quote.id,amount="5.00",currency="GBP",refund=true)),loose=listOf(LooseItem(projectId=p.id,name="Sofa"))))
    private val labels=listOf("notes","condition","value","delivered","awaiting","notLoaded","done","pending","member","budget","estimate","actual","refund","payment","remaining","boxes","items","tasks").associateWith { it }
    private val copy=ReportCopy("Report","User-recorded information",labels,emptyMap(),Locale.UK)
    @Test fun everyReportExcludesOptionalPrivateFieldsByDefault() {
        ReportKind.entries.forEach { kind-> val report=MovingReports.create(data,p,kind,ReportPrivacy(),copy)
            assertFalse(kind.name,MovingReports.text(report).contains("PRIVATE_"))
        }
        val included=MovingReports.text(MovingReports.create(data,p,ReportKind.INVENTORY,ReportPrivacy(notes=true,addresses=true,members=true),copy))
        assertTrue(included.contains("PRIVATE_NOTES")); assertTrue(included.contains("PRIVATE_ADDRESS")); assertTrue(included.contains("PRIVATE_MEMBER")); assertTrue(included.contains("Sofa"))
    }
    @Test fun budgetIncludesNetQuotePaymentsOnceAndKeepsEstimatesSeparate() {
        val report=MovingReports.create(data,p,ReportKind.BUDGET,ReportPrivacy(),copy)
        assertEquals("£25.00",report.rows.single { it.first=="actual" }.second)
        assertEquals("£75.00",report.rows.single { it.first=="remaining" }.second)
    }
    @Test fun reportCsvNeutralisesUserControlledFormulaCells() {
        val report=MovingReport("=HYPERLINK()","@project","now","records",listOf("+cmd" to "-cmd"))
        val out=java.io.ByteArrayOutputStream(); MovingReports.csv(report,out)
        val csv=out.toString("UTF-8"); assertTrue(csv.contains("\"'=HYPERLINK()\"")); assertTrue(csv.contains("\"'+cmd\",\"'-cmd\""))
    }
    @Test fun missingUnitValuesAreNotInventedAsZero() {
        val unknown=data.copy(operations=data.operations.copy(itemOptions=listOf(ItemOptions("item"))))
        assertFalse(MovingReports.create(unknown,p,ReportKind.INVENTORY,ReportPrivacy(values=true),copy).rows.any { it.first=="value" })
        val recorded=unknown.copy(operations=unknown.operations.copy(itemOptions=listOf(ItemOptions("item",value="0.00"))))
        assertEquals("£0.00",MovingReports.create(recorded,p,ReportKind.INVENTORY,ReportPrivacy(values=true),copy).rows.single { it.first=="value" }.second)
    }
}
