package com.example.data

enum class FinancialCategory(val labelId: String, val shortLabel: String) {
    BASIC_CLEANING("Cleaning Dasar", "Basic Clean"),
    DEEP_CLEANING("Deep Cleaning & Khusus", "Deep Clean"),
    SPECIALTY_MATERIAL_CARE("Perawatan Material Khusus", "Material Care"),
    RESTORATION_RECOLORING("Restorasi & Recoloring", "Restorasi"),
    REPAIR_STRUCTURAL("Perbaikan & Struktural", "Repair"),
    CUSTOM_ARTWORK("Custom & Artwork", "Custom Art"),
    ADDON_TREATMENTS("Add-on & Proteksi", "Add-on"),
    EXPRESS_PRIORITY_FEES("Biaya Express & Prioritas", "Express"),
    PICKUP_DELIVERY_FEES("Biaya Antar-Jemput", "Antar-Jemput"),
    OTHER_OPERATIONAL_REVENUE("Pendapatan Operasional Lainnya", "Lainnya");

    companion object {
        fun safeFrom(raw: String?): FinancialCategory =
            entries.firstOrNull { it.name == raw } ?: DEEP_CLEANING
    }
}

enum class OrderPaymentStatus(val labelId: String) {
    UNPAID("Belum Bayar"),
    DP("DP / Sebagian"),
    PAID("Lunas");

    companion object {
        fun safeFrom(raw: String?): OrderPaymentStatus =
            entries.firstOrNull { it.name == raw } ?: UNPAID
    }
}

enum class OrderSource(val labelId: String) {
    POS_COUNTER("POS Counter"),
    WHATSAPP("WhatsApp / Online"),
    B2B("B2B / Korporat"),
    RESELLER("Reseller / Partner");

    companion object {
        fun safeFrom(raw: String?): OrderSource =
            entries.firstOrNull { it.name == raw } ?: POS_COUNTER
    }
}

enum class OpexStatus(val labelId: String) {
    DRAFT("Draft"),
    APPROVED("Disetujui"),
    REJECTED("Ditolak");

    companion object {
        fun safeFrom(raw: String?): OpexStatus =
            entries.firstOrNull { it.name == raw } ?: APPROVED
    }
}

enum class OtherFinancialType(val labelId: String) {
    OTHER_INCOME("Pendapatan Lainnya"),
    OTHER_EXPENSE("Beban Lainnya (Bank/Bunga)"),
    TAX_EXPENSE("Pajak Penghasilan");

    companion object {
        fun safeFrom(raw: String?): OtherFinancialType =
            entries.firstOrNull { it.name == raw } ?: OTHER_EXPENSE
    }
}

enum class OpexCategoryCode(val code: String, val labelId: String, val examples: String) {
    RENT_UTILITIES("RENT_UTILITIES", "Sewa & Utilitas", "Sewa ruko, listrik, air, internet, keamanan, sampah"),
    NON_TECH_PAYROLL("NON_TECH_PAYROLL", "Gaji & Tunjangan Non-Teknisi", "Gaji kasir, admin, CS, kurir, supervisor non-piece-rate"),
    MARKETING_PROMO("MARKETING_PROMO", "Marketing & Promosi", "Meta/TikTok/Google Ads, KOL, voucher, brosur"),
    ADMIN_OFFICE("ADMIN_OFFICE", "Administrasi & Kantor", "ATK, cetak nota, biaya bank/QRIS, legal, akuntansi"),
    EQUIPMENT_MAINTENANCE("EQUIPMENT_MAINTENANCE", "Pemeliharaan Peralatan", "Servis UV box, pengering, kompresor, airbrush"),
    PACKAGING_CONSUMABLES("PACKAGING_CONSUMABLES", "Packaging & Perlengkapan", "Paper bag, box, tag sepatu, silica gel, lakban"),
    DELIVERY_TRANSPORT("DELIVERY_TRANSPORT", "Transportasi & Antar-Jemput", "BBM, parkir, kurir pihak ketiga, tol"),
    SOFTWARE_TECH("SOFTWARE_TECH", "Software & Teknologi", "Langganan POS, cloud, domain, WA bisnis"),
    MISCELLANEOUS_OPEX("MISCELLANEOUS_OPEX", "Operasional Lainnya", "Konsumsi tim, kebersihan toko, perlengkapan darurat"),
    DEPRECIATION_AMORTIZATION("DEPRECIATION_AMORTIZATION", "Depresiasi & Amortisasi", "Penyusutan mesin, renovasi & aset tetap");

    companion object {
        fun safeFrom(raw: String?): OpexCategoryCode =
            entries.firstOrNull { it.code == raw || it.name == raw } ?: MISCELLANEOUS_OPEX
    }
}

enum class FinancialPeriodFilter(val labelId: String) {
    TODAY("Hari Ini"),
    YESTERDAY("Kemarin"),
    THIS_WEEK("Minggu Ini"),
    THIS_MONTH("Bulan Ini"),
    LAST_MONTH("Bulan Lalu"),
    THIS_QUARTER("Kuartal Ini"),
    THIS_YEAR("Tahun Ini"),
    CUSTOM("Kustom")
}

enum class OwnerFinancialReportType(val titleId: String, val subtitleId: String) {
    PNL_MONTHLY("Laporan Laba Rugi (Bulanan / Periode)", "Pendapatan diakui, biaya bahan, upah teknisi, OPEX & laba bersih"),
    PNL_ANNUAL("Laporan Laba Rugi Tahunan", "Rekapitulasi performa keuangan tahun berjalan vs periode sebelumnya"),
    DAILY_OPERATION("Laporan Operasional Harian", "Order baru, pasang sepatu, pendapatan diakui & kontribusi harian"),
    OPEX_DETAIL("Laporan Pengeluaran Operasional (OPEX)", "Rincian biaya operasional per kategori, status & rasio OPEX"),
    SERVICE_PROFITABILITY("Laporan Profitabilitas Layanan", "Kontribusi margin per layanan, kuadran performa & rekomendasi harga"),
    FINANCIAL_PERFORMANCE("Laporan Kinerja & Target Keuangan", "Pencapaian terhadap target Owner, efisiensi unit & kesehatan margin"),
    OWNER_EXECUTIVE_SUMMARY("Ringkasan Eksekutif Owner & Analisis AI", "KPI inti, narasi eksekutif, risiko bisnis & rencana aksi prioritas")
}

data class MasterServiceItem(
    val catalogCode: String,
    val displayName: String,
    val groupName: String,
    val financialCategory: FinancialCategory,
    val workshopServiceCode: ServiceCode,
    val defaultPosPriceRp: Long,
    val defaultDirectMaterialCostRp: Long,
    val isAddon: Boolean = false
)

object ReShoesMasterCatalog {
    val items: List<MasterServiceItem> = listOf(
        // A. Cleaning & Maintenance
        MasterServiceItem("FAST_CLEAN", "Fast Clean", "Cleaning & Maintenance", FinancialCategory.BASIC_CLEANING, ServiceCode.DEEP_CLEAN, 45_000L, 6_000L),
        MasterServiceItem("DEEP_CLEAN", "Deep Clean", "Cleaning & Maintenance", FinancialCategory.DEEP_CLEANING, ServiceCode.DEEP_CLEAN, 75_000L, 12_000L),
        MasterServiceItem("KIDS_SHOES_CLEAN", "Kids Shoes Cleaning", "Cleaning & Maintenance", FinancialCategory.BASIC_CLEANING, ServiceCode.DEEP_CLEAN, 40_000L, 5_000L),
        MasterServiceItem("WOMEN_HEELS_CLEAN", "Women Shoes / Heels Cleaning", "Cleaning & Maintenance", FinancialCategory.DEEP_CLEANING, ServiceCode.DEEP_CLEAN, 80_000L, 12_000L),
        MasterServiceItem("SPORT_CLEAN", "Sport / Running Shoes Cleaning", "Cleaning & Maintenance", FinancialCategory.DEEP_CLEANING, ServiceCode.DEEP_CLEAN, 75_000L, 12_000L),
        MasterServiceItem("BOOTS_CLEAN", "Boots / High-Top Cleaning", "Cleaning & Maintenance", FinancialCategory.DEEP_CLEANING, ServiceCode.DEEP_CLEAN, 95_000L, 16_000L),
        MasterServiceItem("LUXURY_CLEAN", "Luxury / Designer Shoes Cleaning", "Cleaning & Maintenance", FinancialCategory.SPECIALTY_MATERIAL_CARE, ServiceCode.DEEP_CLEAN, 150_000L, 25_000L),
        MasterServiceItem("SANDAL_CLEAN", "Sandal / Slides Cleaning", "Cleaning & Maintenance", FinancialCategory.BASIC_CLEANING, ServiceCode.DEEP_CLEAN, 35_000L, 5_000L),
        MasterServiceItem("WHITE_SHOES_CLEAN", "White Shoes Special Cleaning", "Cleaning & Maintenance", FinancialCategory.DEEP_CLEANING, ServiceCode.DEEP_CLEAN, 85_000L, 15_000L),
        // B. Material-Specific Care
        MasterServiceItem("SUEDE_CARE", "Suede Treatment & Care", "Material-Specific Care", FinancialCategory.SPECIALTY_MATERIAL_CARE, ServiceCode.DEEP_CLEAN, 95_000L, 18_000L),
        MasterServiceItem("NUBUCK_CARE", "Nubuck Treatment", "Material-Specific Care", FinancialCategory.SPECIALTY_MATERIAL_CARE, ServiceCode.DEEP_CLEAN, 95_000L, 18_000L),
        MasterServiceItem("LEATHER_CARE", "Leather Care & Conditioning", "Material-Specific Care", FinancialCategory.SPECIALTY_MATERIAL_CARE, ServiceCode.DEEP_CLEAN, 100_000L, 20_000L),
        MasterServiceItem("PATENT_LEATHER_CARE", "Patent Leather Care", "Material-Specific Care", FinancialCategory.SPECIALTY_MATERIAL_CARE, ServiceCode.DEEP_CLEAN, 105_000L, 20_000L),
        MasterServiceItem("CANVAS_MESH_CARE", "Canvas / Mesh Deep Care", "Material-Specific Care", FinancialCategory.SPECIALTY_MATERIAL_CARE, ServiceCode.DEEP_CLEAN, 80_000L, 14_000L),
        MasterServiceItem("KNIT_FLYKNIT_CARE", "Knit / Flyknit Delicate Care", "Material-Specific Care", FinancialCategory.SPECIALTY_MATERIAL_CARE, ServiceCode.DEEP_CLEAN, 85_000L, 14_000L),
        // C. Whitening & Restoration
        MasterServiceItem("UNYELLOWING_MIDSOLE", "Unyellowing Midsole / Outsole", "Whitening & Restoration", FinancialCategory.RESTORATION_RECOLORING, ServiceCode.UNYELLOWING, 90_000L, 22_000L),
        MasterServiceItem("ICY_SOLE_RESTORE", "Icy Sole Restoration", "Whitening & Restoration", FinancialCategory.RESTORATION_RECOLORING, ServiceCode.UNYELLOWING, 120_000L, 30_000L),
        MasterServiceItem("WHITENING_UPPER", "Whitening Upper", "Whitening & Restoration", FinancialCategory.RESTORATION_RECOLORING, ServiceCode.UNYELLOWING, 95_000L, 20_000L),
        MasterServiceItem("STAIN_REMOVAL", "Stain Removal Intensive", "Whitening & Restoration", FinancialCategory.DEEP_CLEANING, ServiceCode.DEEP_CLEAN, 70_000L, 15_000L),
        MasterServiceItem("MOLD_ODOR_TREATMENT", "Mold & Odor Treatment", "Whitening & Restoration", FinancialCategory.DEEP_CLEANING, ServiceCode.DEEP_CLEAN, 75_000L, 16_000L),
        // D. Recoloring & Repaint
        MasterServiceItem("REPAINT_MIDSOLE", "Repaint Midsole", "Recoloring & Repaint", FinancialCategory.RESTORATION_RECOLORING, ServiceCode.REPAINT, 110_000L, 25_000L),
        MasterServiceItem("REPAINT_UPPER_PARTIAL", "Repaint Upper Partial", "Recoloring & Repaint", FinancialCategory.RESTORATION_RECOLORING, ServiceCode.REPAINT, 130_000L, 30_000L),
        MasterServiceItem("REPAINT_UPPER_FULL", "Repaint Upper Full", "Recoloring & Repaint", FinancialCategory.RESTORATION_RECOLORING, ServiceCode.REPAINT, 180_000L, 42_000L),
        MasterServiceItem("RECOLOR_SUEDE", "Recolor Suede / Nubuck", "Recoloring & Repaint", FinancialCategory.RESTORATION_RECOLORING, ServiceCode.REPAINT, 175_000L, 40_000L),
        MasterServiceItem("RECOLOR_LEATHER", "Recolor Leather", "Recoloring & Repaint", FinancialCategory.RESTORATION_RECOLORING, ServiceCode.REPAINT, 185_000L, 45_000L),
        MasterServiceItem("TOUCHUP_COLOR", "Touch-Up Color", "Recoloring & Repaint", FinancialCategory.RESTORATION_RECOLORING, ServiceCode.REPAINT, 85_000L, 18_000L),
        // E. Repair & Structural Services
        MasterServiceItem("REGLUE_MINOR", "Reglue Minor", "Repair & Structural", FinancialCategory.REPAIR_STRUCTURAL, ServiceCode.REGLUE, 65_000L, 12_000L),
        MasterServiceItem("REGLUE_FULL", "Reglue Full", "Repair & Structural", FinancialCategory.REPAIR_STRUCTURAL, ServiceCode.REGLUE, 125_000L, 26_000L),
        MasterServiceItem("STITCHING_REPAIR", "Stitching / Jahit Sol", "Repair & Structural", FinancialCategory.REPAIR_STRUCTURAL, ServiceCode.REGLUE, 85_000L, 15_000L),
        MasterServiceItem("SOLE_SWAP", "Sole Swap / Ganti Sol", "Repair & Structural", FinancialCategory.REPAIR_STRUCTURAL, ServiceCode.SWAP_SOLE, 280_000L, 95_000L),
        MasterServiceItem("HEEL_PAD_REPAIR", "Heel Pad / Back Lining Repair", "Repair & Structural", FinancialCategory.REPAIR_STRUCTURAL, ServiceCode.REGLUE, 95_000L, 22_000L),
        MasterServiceItem("TOEBOX_PATCH", "Toebox / Upper Patch Repair", "Repair & Structural", FinancialCategory.REPAIR_STRUCTURAL, ServiceCode.REGLUE, 110_000L, 25_000L),
        MasterServiceItem("INSOLE_REPLACE", "Insole Replacement", "Repair & Structural", FinancialCategory.REPAIR_STRUCTURAL, ServiceCode.REGLUE, 60_000L, 18_000L),
        MasterServiceItem("EYELET_LACE_REPAIR", "Eyelet / Lace Tip Repair", "Repair & Structural", FinancialCategory.REPAIR_STRUCTURAL, ServiceCode.REGLUE, 50_000L, 10_000L),
        // F. Custom & Specialty
        MasterServiceItem("CUSTOM_PAINT_ART", "Custom Paint / Artwork", "Custom & Specialty", FinancialCategory.CUSTOM_ARTWORK, ServiceCode.REPAINT, 350_000L, 75_000L),
        MasterServiceItem("CUSTOM_COLORWAY", "Custom Colorway", "Custom & Specialty", FinancialCategory.CUSTOM_ARTWORK, ServiceCode.REPAINT, 260_000L, 55_000L),
        // G. Protection & Add-On
        MasterServiceItem("WATER_REPELLENT", "Water Repellent Coating", "Protection & Add-On", FinancialCategory.ADDON_TREATMENTS, ServiceCode.DEEP_CLEAN, 45_000L, 10_000L, isAddon = true),
        MasterServiceItem("ANTI_BACTERIAL", "Anti-Bacterial & Deodorizer", "Protection & Add-On", FinancialCategory.ADDON_TREATMENTS, ServiceCode.DEEP_CLEAN, 35_000L, 8_000L, isAddon = true),
        MasterServiceItem("SOLE_PROTECTOR", "Sole Protector Installation", "Protection & Add-On", FinancialCategory.ADDON_TREATMENTS, ServiceCode.REGLUE, 120_000L, 40_000L, isAddon = true),
        MasterServiceItem("CREASE_TREATMENT", "Crease Treatment / Uncreasing", "Protection & Add-On", FinancialCategory.ADDON_TREATMENTS, ServiceCode.DEEP_CLEAN, 55_000L, 8_000L, isAddon = true),
        // H. Non-Shoe Care
        MasterServiceItem("BAG_CLEAN_CARE", "Bag Cleaning & Care", "Non-Shoe Care", FinancialCategory.OTHER_OPERATIONAL_REVENUE, ServiceCode.DEEP_CLEAN, 125_000L, 22_000L),
        MasterServiceItem("CAP_CLEANING", "Cap / Hat Cleaning", "Non-Shoe Care", FinancialCategory.OTHER_OPERATIONAL_REVENUE, ServiceCode.DEEP_CLEAN, 50_000L, 8_000L),
        MasterServiceItem("WALLET_LEATHER_CARE", "Wallet / Small Leather Care", "Non-Shoe Care", FinancialCategory.OTHER_OPERATIONAL_REVENUE, ServiceCode.DEEP_CLEAN, 70_000L, 14_000L)
    )

    fun findByCode(code: String?): MasterServiceItem? =
        items.firstOrNull { it.catalogCode == code }

    fun defaultForServiceCode(serviceCode: ServiceCode): MasterServiceItem = when (serviceCode) {
        ServiceCode.DEEP_CLEAN -> findByCode("DEEP_CLEAN")!!
        ServiceCode.REGLUE -> findByCode("REGLUE_FULL")!!
        ServiceCode.REPAINT -> findByCode("REPAINT_UPPER_FULL")!!
        ServiceCode.UNYELLOWING -> findByCode("UNYELLOWING_MIDSOLE")!!
        ServiceCode.SWAP_SOLE -> findByCode("SOLE_SWAP")!!
    }
}

data class OwnerExpenseCategory(
    val code: String,
    val name: String,
    val description: String,
    val active: Boolean = true,
    val sortOrder: Int = 0
)

data class OperatingExpense(
    val id: String = "",
    val expenseDateMillis: Long = System.currentTimeMillis(),
    val categoryCode: String = OpexCategoryCode.RENT_UTILITIES.code,
    val categoryName: String = OpexCategoryCode.RENT_UTILITIES.labelId,
    val title: String = "",
    val description: String? = null,
    val amountRp: Long = 0L,
    val paymentMethod: String = "Transfer Bank",
    val vendorName: String? = null,
    val paymentAccount: String? = null,
    val receiptImageBase64: String? = null,
    val status: String = OpexStatus.APPROVED.name,
    val createdById: String = "",
    val createdByName: String = "",
    val approvedById: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val opexStatus: OpexStatus get() = OpexStatus.safeFrom(status)
}

data class OwnerFinancialTarget(
    val id: String = "target_default",
    val periodLabel: String = "DEFAULT",
    val targetMonthlyRevenueRp: Long = 25_000_000L,
    val targetContributionMarginPct: Double = 55.0,
    val targetOperatingProfitMarginPct: Double = 30.0,
    val maxOpexRatioPct: Double = 25.0,
    val updatedById: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class FinancialPeriodSnapshot(
    val id: String = "",
    val periodLabel: String = "",
    val periodStartMillis: Long = 0L,
    val periodEndMillis: Long = 0L,
    val recognizedRevenueRp: Long = 0L,
    val directMaterialCostRp: Long = 0L,
    val approvedTechnicianWagesRp: Long = 0L,
    val contributionProfitRp: Long = 0L,
    val totalOpexRp: Long = 0L,
    val operatingProfitRp: Long = 0L,
    val otherIncomeRp: Long = 0L,
    val otherExpenseRp: Long = 0L,
    val taxExpenseRp: Long = 0L,
    val netProfitRp: Long = 0L,
    val totalOrdersCount: Int = 0,
    val totalPairsCount: Int = 0,
    val lockedById: String = "",
    val lockedByName: String = "",
    val lockedAtMillis: Long = System.currentTimeMillis()
)

data class OtherFinancialEntry(
    val id: String = "",
    val entryDateMillis: Long = System.currentTimeMillis(),
    val entryType: String = OtherFinancialType.OTHER_EXPENSE.name,
    val title: String = "",
    val notes: String? = null,
    val amountRp: Long = 0L,
    val createdById: String = "",
    val createdByName: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val typeEnum: OtherFinancialType get() = OtherFinancialType.safeFrom(entryType)
}
