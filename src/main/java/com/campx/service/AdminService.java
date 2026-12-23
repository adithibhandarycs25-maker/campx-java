package com.campx.service;

import com.campx.dao.ListingDao;
import com.campx.dao.RequestDao;
import com.campx.dao.UserDao;
import com.campx.exception.BadRequestException;
import com.campx.exception.ConflictException;
import com.campx.exception.ResourceNotFoundException;
import com.campx.model.dto.ReportView;
import com.campx.model.enums.ListingType;
import com.campx.model.enums.RequestStatus;
import com.campx.model.enums.ResolutionOutcome;
import com.campx.model.listing.Listing;
import com.campx.model.request.ExchangeRequest;
import com.campx.model.user.User;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Moderation business logic reserved for {@link com.campx.model.user.AdminUser} accounts.
 */
@Service
public class AdminService {

    private final RequestDao requestDao;
    private final ListingDao listingDao;
    private final UserDao userDao;

    public AdminService(RequestDao requestDao, ListingDao listingDao, UserDao userDao) {
        this.requestDao = requestDao;
        this.listingDao = listingDao;
        this.userDao = userDao;
    }

    public Map<String, List<ReportView>> listOpenReports() {
        List<ReportView> reports = requestDao.findDisputedReports().stream()
                .map(ReportView::from)
                .toList();
        return Map.of("reports", reports);
    }

    public Map<String, String> resolveReport(User admin, String requestId, Map<String, Object> body) {
        ResolutionOutcome outcome = ResolutionOutcome.fromParam(stringField(body, "outcome"))
                .orElseThrow(() -> new BadRequestException("Choose whether the exchange completed or was cancelled."));
        String note = ValidationUtils.truncate(stringField(body, "note").trim(), 500);
        if (note.length() < 5) {
            throw new BadRequestException("Add a short resolution note (5+ characters).");
        }
        ExchangeRequest report = requestDao.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found."));
        if (report.getStatus() != RequestStatus.DISPUTED) {
            throw new ConflictException("This report is already closed.");
        }
        boolean deactivateListing = outcome == ResolutionOutcome.COMPLETED && report.getType() == ListingType.SALE;
        requestDao.resolveReportTransactional(
                report,
                outcome.getTargetStatus(),
                note,
                Instant.now().toString(),
                admin.getId(),
                deactivateListing
        );
        return Map.of("message", "Report resolved.");
    }

    public Map<String, String> hideListing(String listingId, Map<String, Object> body) {
        Listing listing = listingDao.findById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found."));
        if (!listing.isActive()) {
            throw new ConflictException("This listing is already hidden.");
        }
        String reason = ValidationUtils.truncate(stringField(body, "reason").trim(), 300);
        listingDao.hide(listing.getId(), Instant.now().toString(), reason.isEmpty() ? null : reason);
        return Map.of("message", "Listing hidden.");
    }

    public Map<String, String> suspendUser(User admin, String targetUserId, Map<String, Object> body) {
        User target = validateModerationTarget(admin, targetUserId);
        if (target.isSuspended()) {
            throw new ConflictException("This account is already suspended.");
        }
        String reason = ValidationUtils.truncate(stringField(body, "reason").trim(), 300);
        userDao.suspend(target.getId(), Instant.now().toString(), reason.isEmpty() ? null : reason);
        return Map.of("message", "Account suspended.");
    }

    public Map<String, String> restoreUser(User admin, String targetUserId) {
        User target = validateModerationTarget(admin, targetUserId);
        userDao.restore(target.getId());
        return Map.of("message", "Account restored.");
    }

    private User validateModerationTarget(User admin, String targetUserId) {
        User target = userDao.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found."));
        if (target.getId().equals(admin.getId())) {
            throw new BadRequestException("You cannot change your own access.");
        }
        if (!target.canBeSuspended()) {
            throw new ConflictException("Administrator accounts cannot be suspended here.");
        }
        return target;
    }

    private String stringField(Map<String, Object> body, String key) {
        if (body == null || !body.containsKey(key) || body.get(key) == null) {
            return "";
        }
        return String.valueOf(body.get(key));
    }
}
