package com.example

import android.app.Application
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ReShoesRepository
import com.example.data.local.ReShoesDatabase
import com.example.ui.ReShoesViewModel
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.AuditAndProfileScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateOrderDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.OrderReceiptAndWhatsAppDialog
import com.example.ui.screens.PosPrinterWhatsAppScreen
import com.example.ui.screens.QualityControlScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.ServicesScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.TechniciansScreen
import com.example.ui.screens.WaitingListScreen
import com.example.ui.screens.owner.OwnerFinancialCenterScreen
import com.example.ui.theme.AppBreakpoints
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppComponentSize
import com.example.ui.theme.AppIconSize
import com.example.ui.theme.AppRadius
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.ReShoesTheme
import com.example.ui.theme.tabular
import com.example.util.configureAppCheck

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            ReShoesTheme {
                ReShoesAppRoot()
            }
        }
    }
}

private data class PrimaryNavItem(
    val route: String,
    val label: String,
    val iconOutlined: ImageVector,
    val iconFilled: ImageVector,
    val badgeCount: Int = 0
)

@Composable
private fun ReShoesAppRoot() {
    val context = LocalContext.current
    val app = context.applicationContext as Application

    val viewModel: ReShoesViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val db = ReShoesDatabase.getInstance(app)
                val repository = ReShoesRepository(db = db)
                ReShoesViewModel(repository = repository)
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // PIN Gate — no Google Sign-In
    if (uiState.loggedInAccount == null) {
        AuthScreen(
            uiState = uiState,
            onSubmitPin = { accountId, rawPin ->
                viewModel.verifyPinLogin(accountId, rawPin)
            },
            onClearError = { viewModel.clearAuthError() }
        )
        return
    }

    var currentRoute by rememberSaveable(uiState.currentUserId) { mutableStateOf("dashboard") }
    var showCreateOrderDialog by rememberSaveable { mutableStateOf(false) }

    val navItems = if (uiState.isManager) {
        listOf(
            PrimaryNavItem("dashboard", "Beranda", Icons.Outlined.Dashboard, Icons.Filled.Dashboard),
            PrimaryNavItem("waiting", "Antrean", Icons.Outlined.HourglassTop, Icons.Filled.HourglassTop, uiState.kpis.waitingCount),
            PrimaryNavItem("tasks", "Tugas", Icons.Outlined.Build, Icons.Filled.Build, uiState.kpis.inProgressCount + uiState.kpis.reworkCount),
            PrimaryNavItem("qc", "QC", Icons.Outlined.Verified, Icons.Filled.Verified, uiState.kpis.pendingQcCount),
            PrimaryNavItem("finance", "Keuangan", Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWallet)
        )
    } else {
        listOf(
            PrimaryNavItem("dashboard", "Beranda", Icons.Outlined.Dashboard, Icons.Filled.Dashboard),
            PrimaryNavItem("waiting", "Antrean", Icons.Outlined.HourglassTop, Icons.Filled.HourglassTop, uiState.kpis.waitingCount),
            PrimaryNavItem("tasks", "Tugas", Icons.Outlined.Build, Icons.Filled.Build, uiState.kpis.inProgressCount + uiState.kpis.reworkCount),
            PrimaryNavItem("finance", "Upah", Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWallet),
            PrimaryNavItem("audit_profile", "Akun", Icons.Outlined.Key, Icons.Filled.Key)
        )
    }

    val primaryRoutes = remember(navItems) { navItems.map { it.route }.toSet() }
    val isPrimaryRoute = currentRoute in primaryRoutes

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        val useNavRail = maxWidth >= AppBreakpoints.TabletRail

        Scaffold(
            containerColor = AppColors.Background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = AppColors.ModalBackground,
                        contentColor = AppColors.TextPrimary,
                        actionColor = AppColors.PrimaryHover,
                        shape = RoundedCornerShape(AppRadius.Lg)
                    )
                }
            },
            bottomBar = {
                if (!useNavRail && isPrimaryRoute) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(
                            thickness = AppComponentSize.BorderHairline,
                            color = AppColors.DividerSubtle
                        )
                        NavigationBar(
                            containerColor = AppColors.SurfacePrimary,
                            tonalElevation = 0.dp
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentRoute = item.route },
                                    modifier = Modifier.testTag("nav_${item.route}"),
                                    icon = {
                                        val iconVec = if (selected) item.iconFilled else item.iconOutlined
                                        if (item.badgeCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(
                                                        containerColor = AppColors.Primary,
                                                        contentColor = AppColors.TextInverted
                                                    ) {
                                                        Text(
                                                            text = if (item.badgeCount > 99) "99+" else "${item.badgeCount}",
                                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = iconVec,
                                                    contentDescription = item.label,
                                                    modifier = Modifier.size(AppIconSize.Nav)
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = iconVec,
                                                contentDescription = item.label,
                                                modifier = Modifier.size(AppIconSize.Nav)
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = AppColors.PrimaryHover,
                                        selectedTextColor = AppColors.TextPrimary,
                                        indicatorColor = AppColors.PrimaryTint,
                                        unselectedIconColor = AppColors.TextMuted,
                                        unselectedTextColor = AppColors.TextMuted
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && isPrimaryRoute) {
                    NavigationRail(
                        containerColor = AppColors.SurfacePrimary,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(AppSpacing.Sm))
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentRoute = item.route },
                                modifier = Modifier.testTag("rail_${item.route}"),
                                icon = {
                                    val iconVec = if (selected) item.iconFilled else item.iconOutlined
                                    if (item.badgeCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = AppColors.Primary,
                                                    contentColor = AppColors.TextInverted
                                                ) {
                                                    Text(
                                                        text = "${item.badgeCount}",
                                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        ) {
                                            Icon(iconVec, contentDescription = item.label, modifier = Modifier.size(AppIconSize.Nav))
                                        }
                                    } else {
                                        Icon(iconVec, contentDescription = item.label, modifier = Modifier.size(AppIconSize.Nav))
                                    }
                                },
                                label = {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = AppColors.PrimaryHover,
                                    selectedTextColor = AppColors.TextPrimary,
                                    indicatorColor = AppColors.PrimaryTint,
                                    unselectedIconColor = AppColors.TextMuted,
                                    unselectedTextColor = AppColors.TextMuted
                                )
                            )
                        }
                    }
                    VerticalDivider(
                        thickness = AppComponentSize.BorderHairline,
                        color = AppColors.DividerSubtle
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    if (uiState.isBusy) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = AppColors.Primary,
                            trackColor = AppColors.SurfaceElevated
                        )
                    }

                    if (!uiState.errorMessage.isNullOrBlank()) {
                        Surface(
                            color = AppColors.ErrorContainer,
                            shape = RoundedCornerShape(AppRadius.Lg),
                            border = BorderStroke(1.dp, AppColors.Error.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppSpacing.Md, vertical = AppSpacing.Xs)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = AppSpacing.Sm, vertical = AppSpacing.Xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = uiState.errorMessage ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.Error,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(AppSpacing.Xs))
                                IconButton(
                                    onClick = { viewModel.clearError() },
                                    modifier = Modifier.size(AppComponentSize.MinTouchTarget)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Tutup pesan galat",
                                        tint = AppColors.Error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.isInitializing && uiState.serviceTemplates.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.Sm)
                            ) {
                                CircularProgressIndicator(
                                    color = AppColors.Primary,
                                    trackColor = AppColors.SurfaceElevated,
                                    strokeWidth = 2.5.dp
                                )
                                Text(
                                    text = "Menyiapkan workspace ReShoes...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AppColors.TextSecondary
                                )
                            }
                        }
                    } else {
                        when (currentRoute) {
                            "dashboard" -> DashboardScreen(
                                uiState = uiState,
                                onNavigateRoute = { route -> currentRoute = route },
                                onOpenNewOrder = {
                                    if (uiState.isManager) showCreateOrderDialog = true
                                }
                            )
                            "waiting" -> WaitingListScreen(
                                uiState = uiState,
                                onClaimTask = { assignment, tech ->
                                    viewModel.claimAssignment(assignment, tech)
                                }
                            )
                            "tasks" -> TasksScreen(
                                uiState = uiState,
                                onStartTask = { assignment -> viewModel.startAssignment(assignment) },
                                onUploadPhoto = { assignment, type, base64, caption ->
                                    viewModel.uploadWorkPhoto(assignment, type, base64, caption)
                                },
                                onSubmitToQc = { assignment, notes, onDone ->
                                    viewModel.submitToQc(assignment, notes, onDone)
                                },
                                onReassignTask = { assignment, newTech, reason ->
                                    viewModel.reassignAssignment(assignment, newTech, reason)
                                },
                                onRecordWhatsAppLog = { eventKey, orderId, orderNumber, shoeId, stageCode, templateKey, recipientPhone, messageBody, attachmentPath, status, isResend, errorMessage, toastMessage ->
                                    viewModel.recordWhatsAppMessageLog(
                                        eventKey = eventKey,
                                        orderId = orderId,
                                        orderNumber = orderNumber,
                                        shoeId = shoeId,
                                        stageCode = stageCode,
                                        templateKey = templateKey,
                                        recipientPhone = recipientPhone,
                                        messageBody = messageBody,
                                        attachmentPath = attachmentPath,
                                        status = status,
                                        isResend = isResend,
                                        errorMessage = errorMessage,
                                        toastMessage = toastMessage
                                    )
                                }
                            )
                            "qc" -> QualityControlScreen(
                                uiState = uiState,
                                onProcessQc = { assignment, inspectorId, inspectorName, approved, notes, rejectionReason, evidenceBase64 ->
                                    viewModel.processQcInspection(
                                        assignment = assignment,
                                        inspectorId = inspectorId,
                                        inspectorName = inspectorName,
                                        approved = approved,
                                        notes = notes,
                                        rejectionReason = rejectionReason,
                                        evidenceBase64 = evidenceBase64
                                    )
                                }
                            )
                            "finance" -> FinanceScreen(
                                uiState = uiState,
                                onSelectPayrollMonth = { viewModel.setSelectedPayrollMonth(it) },
                                onGeneratePayroll = { viewModel.generateMonthlyPayroll(it) },
                                onAdvancePayrollStatus = { payroll, status ->
                                    viewModel.advancePayrollStatus(payroll, status)
                                },
                                onAddAdjustment = { payroll, amount, reason ->
                                    viewModel.addAdjustment(payroll, amount, reason)
                                },
                                onRecordPayment = { payroll, amount, method, ref, receiptBase64 ->
                                    viewModel.recordPayment(payroll, amount, method, ref, receiptBase64)
                                }
                            )
                            "orders" -> OrdersScreen(
                                uiState = uiState,
                                onOpenNewOrder = {
                                    if (uiState.isManager) showCreateOrderDialog = true
                                },
                                onRecordOrderPayment = { order, amount, method, onDone ->
                                    viewModel.recordOrderPosPayment(order, amount, method, onDone)
                                },
                                onUpdateShoeFinancials = { shoe, price, materialCost, onDone ->
                                    viewModel.updateShoeFinancials(shoe, price, materialCost, onDone)
                                },
                                onAddPhotosToOrder = { ctx, order, photos ->
                                    viewModel.addPhotosToOrder(ctx, order, null, photos)
                                },
                                onRecordWhatsAppLog = { eventKey, orderId, orderNumber, shoeId, stageCode, templateKey, recipientPhone, messageBody, attachmentPath, status, isResend, errorMessage, toastMessage ->
                                    viewModel.recordWhatsAppMessageLog(
                                        eventKey = eventKey,
                                        orderId = orderId,
                                        orderNumber = orderNumber,
                                        shoeId = shoeId,
                                        stageCode = stageCode,
                                        templateKey = templateKey,
                                        recipientPhone = recipientPhone,
                                        messageBody = messageBody,
                                        attachmentPath = attachmentPath,
                                        status = status,
                                        isResend = isResend,
                                        errorMessage = errorMessage,
                                        toastMessage = toastMessage
                                    )
                                },
                                onBack = { currentRoute = "dashboard" }
                            )
                            "pos_printer_whatsapp" -> PosPrinterWhatsAppScreen(
                                uiState = uiState,
                                onSavePrinterSettings = { settings, onDone ->
                                    viewModel.savePrinterReceiptSettings(settings, onDone)
                                },
                                onSaveWhatsAppTemplate = { template, onDone ->
                                    viewModel.saveWhatsAppTemplate(template, onDone)
                                },
                                onRecordWhatsAppLog = { eventKey, orderId, orderNumber, shoeId, stageCode, templateKey, recipientPhone, messageBody, attachmentPath, status, isResend, errorMessage, toastMessage ->
                                    viewModel.recordWhatsAppMessageLog(
                                        eventKey = eventKey,
                                        orderId = orderId,
                                        orderNumber = orderNumber,
                                        shoeId = shoeId,
                                        stageCode = stageCode,
                                        templateKey = templateKey,
                                        recipientPhone = recipientPhone,
                                        messageBody = messageBody,
                                        attachmentPath = attachmentPath,
                                        status = status,
                                        isResend = isResend,
                                        errorMessage = errorMessage,
                                        toastMessage = toastMessage
                                    )
                                },
                                onBack = { currentRoute = "dashboard" }
                            )
                            "owner_financial_center" -> OwnerFinancialCenterScreen(
                                uiState = uiState,
                                onSelectPeriodFilter = { filter, startMs, endMs ->
                                    viewModel.setFinancialPeriodFilter(filter, startMs, endMs)
                                },
                                onSaveOpex = { existingId, dateMs, catCode, title, desc, amt, method, vendor, account, receipt, status, onDone ->
                                    viewModel.saveOperatingExpense(
                                        existingId = existingId,
                                        expenseDateMillis = dateMs,
                                        categoryCode = catCode,
                                        title = title,
                                        description = desc,
                                        amountRp = amt,
                                        paymentMethod = method,
                                        vendorName = vendor,
                                        paymentAccount = account,
                                        receiptImageBase64 = receipt,
                                        status = status,
                                        onSuccess = onDone
                                    )
                                },
                                onUpdateOpexStatus = { id, status ->
                                    viewModel.updateOperatingExpenseStatus(id, status)
                                },
                                onDeleteOpex = { id ->
                                    viewModel.deleteOperatingExpense(id)
                                },
                                onSaveTarget = { rev, cmPct, opmPct, maxOpex, onDone ->
                                    viewModel.saveFinancialTarget(rev, cmPct, opmPct, maxOpex, onDone)
                                },
                                onSaveOtherEntry = { dateMs, type, title, notes, amt, onDone ->
                                    viewModel.saveOtherFinancialEntry(dateMs, type, title, notes, amt, onDone)
                                },
                                onDeleteOtherEntry = { id ->
                                    viewModel.deleteOtherFinancialEntry(id)
                                },
                                onLockSnapshot = { viewModel.lockCurrentFinancialSnapshot() },
                                onRunAiAnalysis = { viewModel.runAiFinancialAnalysis() },
                                onBack = { currentRoute = "dashboard" }
                            )
                            "services" -> ServicesScreen(
                                uiState = uiState,
                                onSaveTemplate = { tpl, name, desc, stages, onDone ->
                                    viewModel.saveServiceTemplate(tpl, name, desc, stages, onDone)
                                },
                                onBack = { currentRoute = "dashboard" }
                            )
                            "technicians" -> TechniciansScreen(
                                uiState = uiState,
                                onSaveTechnician = { id, name, phone, role, skills, maxTasks, active, onDone ->
                                    viewModel.saveTechnician(id, name, phone, role, skills, maxTasks, active, onDone)
                                },
                                onBack = { currentRoute = "dashboard" }
                            )
                            "reports" -> ReportsScreen(
                                uiState = uiState,
                                onBack = { currentRoute = "dashboard" }
                            )
                            "archive" -> ArchiveScreen(
                                uiState = uiState,
                                onRunDryRun = { viewModel.runArchiveDryRun() },
                                onGenerateArchive = { viewModel.generateArchiveBatch() },
                                onVerifyArchive = { viewModel.verifyArchiveBatch(it) },
                                onApproveReset = { viewModel.approveArchiveReset(it) },
                                onExecuteReset = { viewModel.executeArchiveReset(it) },
                                onBack = { currentRoute = "dashboard" }
                            )
                            "audit_profile" -> AuditAndProfileScreen(
                                uiState = uiState,
                                onUpdateSettings = { shopName, maxTasks, cycleMonths ->
                                    viewModel.updateSettings(shopName, maxTasks, cycleMonths)
                                },
                                onChangeAccountPin = { targetId, curPin, newPin, onDone ->
                                    viewModel.changeAccountPin(targetId, curPin, newPin, onDone)
                                },
                                onSignOut = { viewModel.logout() },
                                onBack = { currentRoute = "dashboard" },
                                showBackButton = uiState.isManager
                            )
                            else -> DashboardScreen(
                                uiState = uiState,
                                onNavigateRoute = { route -> currentRoute = route },
                                onOpenNewOrder = {
                                    if (uiState.isManager) showCreateOrderDialog = true
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showCreateOrderDialog && uiState.isManager) {
            CreateOrderDialog(
                onDismiss = { showCreateOrderDialog = false },
                onCreateOrder = { customerName, customerPhone, notes, deadlineMillis, shoeInputs, billing, appContext, initialPhotos ->
                    viewModel.createOrder(
                        customerName = customerName,
                        customerPhone = customerPhone,
                        notes = notes,
                        deadlineMillis = deadlineMillis,
                        shoeInputs = shoeInputs,
                        billing = billing,
                        appContext = appContext,
                        initialPhotos = initialPhotos,
                        onSuccess = { showCreateOrderDialog = false }
                    )
                }
            )
        }

        val createdOrderNum = uiState.recentlyCreatedOrderNumber
        val createdOrder = remember(createdOrderNum, uiState.orders) {
            if (createdOrderNum.isNullOrBlank()) null
            else uiState.orders.firstOrNull { it.orderNumber == createdOrderNum }
        }
        if (createdOrder != null) {
            OrderReceiptAndWhatsAppDialog(
                order = createdOrder,
                shoes = uiState.shoes.filter { it.orderId == createdOrder.id },
                orderPhotos = uiState.orderPhotos.filter { it.orderId == createdOrder.id },
                uiState = uiState,
                onRecordWhatsAppLog = { eventKey, orderId, orderNumber, shoeId, stageCode, templateKey, recipientPhone, messageBody, attachmentPath, status, isResend, errorMessage, toastMessage ->
                    viewModel.recordWhatsAppMessageLog(
                        eventKey = eventKey,
                        orderId = orderId,
                        orderNumber = orderNumber,
                        shoeId = shoeId,
                        stageCode = stageCode,
                        templateKey = templateKey,
                        recipientPhone = recipientPhone,
                        messageBody = messageBody,
                        attachmentPath = attachmentPath,
                        status = status,
                        isResend = isResend,
                        errorMessage = errorMessage,
                        toastMessage = toastMessage
                    )
                },
                onDismiss = { viewModel.clearRecentlyCreatedOrderNumber() }
            )
        }
    }
}
