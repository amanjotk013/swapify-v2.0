package com.swapify.controller;

import com.swapify.config.CreditConfig;
import com.swapify.model.CreditBalance;
import com.swapify.model.CreditTransaction;
import com.swapify.model.User;
import com.swapify.repository.CreditRepository;
import com.swapify.service.CreditService;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// REST controller exposing wallet balance, ledger transactions, and credit rules.
@RestController
@RequestMapping("/api")
public class CreditController {

    private final CreditService creditService;
    private final CreditRepository creditRepository;
    private final CreditConfig creditConfig;
    private final AuthHelper authHelper;

    public CreditController(CreditService creditService,
                            CreditRepository creditRepository,
                            CreditConfig creditConfig,
                            AuthHelper authHelper) {
        this.creditService = creditService;
        this.creditRepository = creditRepository;
        this.creditConfig = creditConfig;
        this.authHelper = authHelper;
    }

    // GET /api/credits/balance - Retrieves current student's credit wallet balances
    @GetMapping({"/credits/balance", "/balance"})
    public ResponseEntity<Map<String, Object>> getBalance(HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        CreditBalance balance = creditService.getBalance(user.getId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("balance", balance);
        result.put("canSpend", balance.getAvailableBalance() > creditConfig.spendingFloor);
        result.put("isLowBalance", balance.getAvailableBalance() <= creditConfig.lowBalanceThreshold);
        result.put("minDebtLimit", creditConfig.minDebtLimit);
        result.put("disclaimer", CreditConfig.RULES_DISCLAIMER);
        return ResponseEntity.ok(result);
    }

    // GET /api/credits/transactions - Paginated immutable credit ledger transactions
    @GetMapping({"/credits/transactions", "/transactions"})
    public ResponseEntity<Map<String, Object>> getTransactions(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int limit,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);

        int safePage = Math.max(1, page);
        int safeLimit = Math.min(50, Math.max(1, limit));
        int offset = (safePage - 1) * safeLimit;

        List<CreditTransaction> transactions = creditRepository.getUserTransactions(user.getId(), safeLimit, offset);
        int total = creditRepository.countUserTransactions(user.getId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("transactions", transactions);
        result.put("page", safePage);
        result.put("limit", safeLimit);
        result.put("total", total);
        result.put("totalPages", (int) Math.ceil((double) total / safeLimit));
        return ResponseEntity.ok(result);
    }

    // GET /api/credits/rules - Returns dynamic credit policy values, earning rates, and disclaimers
    @GetMapping({"/credits/rules", "/rules"})
    public ResponseEntity<Map<String, Object>> getRules() {
        Map<String, Object> rules = new LinkedHashMap<>();
        rules.put("success", true);
        rules.put("disclaimer", CreditConfig.RULES_DISCLAIMER);
        rules.put("minutesPerCredit", creditConfig.minutesPerCredit);
        rules.put("maxCreditsPerSession", creditConfig.maxCreditsPerSession);
        rules.put("signupBonus", creditConfig.signupBonus);
        rules.put("profileBonus", creditConfig.profileBonus);
        rules.put("demandBonus", creditConfig.demandBonus);
        rules.put("reviewBonus", creditConfig.reviewBonus);
        rules.put("firstSessionBonus", creditConfig.firstSessionBonus);
        rules.put("profileBoostCost", creditConfig.profileBoostCost);
        rules.put("profileBoostDays", creditConfig.profileBoostDays);
        rules.put("pendingReleaseHours", creditConfig.pendingReleaseHours);
        rules.put("minDebtLimit", creditConfig.minDebtLimit);
        rules.put("spendingFloor", creditConfig.spendingFloor);
        rules.put("maxEarnedPerDay", creditConfig.maxEarnedPerDay);
        rules.put("maxPairSessions7Days", creditConfig.maxPairSessions7Days);
        rules.put("minSessionElapsedMinutes", creditConfig.minSessionElapsedMinutes);
        return ResponseEntity.ok(rules);
    }

    // POST /api/credits/boost or /api/boost - Purchases 7-day profile boost for 5 credits
    @PostMapping({"/credits/boost", "/boost"})
    public ResponseEntity<Map<String, Object>> buyBoost(HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        creditService.buyBoost(user.getId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "⚡ Profile boosted for " + creditConfig.profileBoostDays + " days! Your profile will rank higher in Browse with a Boosted badge.");
        result.put("boost", creditService.getActiveBoost(user.getId()));
        return ResponseEntity.ok(result);
    }

    // GET /api/credits/boost or /api/boost - Retrieves active profile boost status
    @GetMapping({"/credits/boost", "/boost"})
    public ResponseEntity<Map<String, Object>> getActiveBoost(HttpServletRequest request, HttpServletResponse response) {
        User user = authHelper.requireLogin(request, response);
        Map<String, Object> boost = creditService.getActiveBoost(user.getId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("hasActiveBoost", boost != null);
        result.put("boost", boost);
        result.put("cost", creditConfig.profileBoostCost);
        result.put("days", creditConfig.profileBoostDays);
        return ResponseEntity.ok(result);
    }
}
