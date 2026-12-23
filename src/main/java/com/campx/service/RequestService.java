package com.campx.service;

import com.campx.dao.ListingDao;
import com.campx.dao.RequestDao;
import com.campx.exception.BadRequestException;
import com.campx.exception.ConflictException;
import com.campx.exception.ForbiddenException;
import com.campx.exception.ResourceNotFoundException;
import com.campx.model.dto.RequestView;
import com.campx.model.enums.RequestRole;
import com.campx.model.enums.RequestStatus;
import com.campx.model.listing.Listing;
import com.campx.model.request.ExchangeRequest;
import com.campx.model.user.User;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Manages the full exchange lifecycle using polymorphic {@link Listing} behavior:
 * idempotent creation, date validation, conflict-safe acceptance, mutual handover,
 * mutual return, damage reports, and disputes.
 */
@Service
public class RequestService {

    public record CreateResult(String id, boolean created) {}

    private final ListingDao listingDao;
    private final RequestDao requestDao;

    public RequestService(ListingDao listingDao, RequestDao requestDao) {
        this.listingDao = listingDao;
        this.requestDao = requestDao;
    }

    public CreateResult createRequest(User requester, Map<String, Object> body) {
        String listingId = stringField(body, "listingId");
        Listing listing = listingDao.findActiveById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("This listing is no longer available."));
        if (listing.getOwnerId().equals(requester.getId())) {
            throw new BadRequestException("You cannot request your own listing.");
        }

        String idempotencyKey = stringField(body, "idempotencyKey");
        if (!ValidationUtils.isValidIdempotencyKey(idempotencyKey)) {
            throw new BadRequestException("Please retry sending your request.");
        }

        String message = stringField(body, "message").trim();
        if (message.length() > 500) {
            throw new BadRequestException("Your message must be 500 characters or less.");
        }

        String startDate = null;
        String endDate = null;
        long days = 0;
        String todayUtc = LocalDate.now(ZoneOffset.UTC).toString();

        if (listing.requiresDateRange()) {
            startDate = listing.requiresStartDate() ? stringField(body, "startDate") : todayUtc;
            endDate = stringField(body, "endDate");
            if (!ValidationUtils.isValidDate(startDate)
                    || !ValidationUtils.isValidDate(endDate)
                    || endDate.compareTo(startDate) <= 0) {
                throw new BadRequestException("Choose valid pickup and return dates.");
            }
            days = ChronoUnit.DAYS.between(LocalDate.parse(startDate), LocalDate.parse(endDate));
            if (days > listing.getMaxRentalDays()) {
                throw new BadRequestException(
                        "The maximum borrowing period is " + listing.getMaxRentalDays() + " days.");
            }
            if (startDate.compareTo(todayUtc) < 0) {
                throw new BadRequestException("The pickup date cannot be in the past.");
            }
        }

        int fee = listing.calculateFee(days);
        int deposit = listing.calculateDeposit();

        Optional<String> existingId = requestDao.findIdByRequesterAndIdempotencyKey(requester.getId(), idempotencyKey);
        if (existingId.isPresent()) {
            return new CreateResult(existingId.get(), false);
        }

        String id = ValidationUtils.newId();
        requestDao.insert(
                id,
                listing.getId(),
                listing.getOwnerId(),
                requester.getId(),
                listing.getType(),
                startDate,
                endDate,
                fee,
                deposit,
                message,
                idempotencyKey,
                Instant.now().toString()
        );
        return new CreateResult(id, true);
    }

    public List<RequestView> listRequests(User user, String roleParam) {
        RequestRole role = RequestRole.fromParam(roleParam)
                .orElseThrow(() -> new BadRequestException("Choose requester or owner."));
        return requestDao.findByRole(user.getId(), role).stream()
                .map(RequestView::from)
                .toList();
    }

    public Map<String, String> performAction(
            User user,
            String requestId,
            String action,
            Map<String, Object> body
    ) {
        ExchangeRequest request = requestDao.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found."));
        if (!request.isParticipant(user.getId())) {
            throw new ForbiddenException("You are not part of this request.");
        }
        boolean isOwner = request.isOwner(user.getId());
        Map<String, Object> safeBody = body == null ? Map.of() : body;

        switch (action) {
            case "accept" -> handleAccept(request, isOwner);
            case "reject" -> handleReject(request, isOwner);
            case "cancel" -> handleCancel(request, user);
            case "handover" -> handleHandover(request, isOwner);
            case "return" -> handleReturn(request, isOwner, safeBody);
            case "dispute" -> handleDispute(request, safeBody);
            default -> throw new ResourceNotFoundException("Not found.");
        }
        return Map.of("message", "Request updated.");
    }

    private void handleAccept(ExchangeRequest request, boolean isOwner) {
        if (!isOwner || request.getStatus() != RequestStatus.PENDING) {
            throw new ConflictException("Only the owner can respond to a pending request.");
        }
        requestDao.acceptRequestTransactional(request);
    }

    private void handleReject(ExchangeRequest request, boolean isOwner) {
        if (!isOwner || request.getStatus() != RequestStatus.PENDING) {
            throw new ConflictException("Only the owner can respond to a pending request.");
        }
        requestDao.updateStatus(request.getId(), RequestStatus.REJECTED);
    }

    private void handleCancel(ExchangeRequest request, User user) {
        boolean canRequesterCancelPending =
                request.getStatus() == RequestStatus.PENDING && request.getRequesterId().equals(user.getId());
        boolean canEitherCancelAccepted =
                request.getStatus() == RequestStatus.ACCEPTED
                        && !request.isOwnerHandover()
                        && !request.isRequesterHandover();
        if (!canRequesterCancelPending && !canEitherCancelAccepted) {
            throw new ConflictException("This request can no longer be cancelled.");
        }
        requestDao.updateStatus(request.getId(), RequestStatus.CANCELLED);
    }

    private void handleHandover(ExchangeRequest request, boolean isOwner) {
        if (request.getStatus() != RequestStatus.ACCEPTED) {
            throw new ConflictException("This request is not awaiting a handover.");
        }
        requestDao.confirmHandover(request.getId(), isOwner);
    }

    private void handleReturn(ExchangeRequest request, boolean isOwner, Map<String, Object> body) {
        boolean damaged = Boolean.TRUE.equals(body.get("damaged"));
        if (damaged) {
            if (!isOwner || request.getStatus() != RequestStatus.HANDED_OVER) {
                throw new ConflictException("Only the owner can report damage during an active exchange.");
            }
            String notes = ValidationUtils.truncate(stringField(body, "notes").trim(), 1000);
            requestDao.reportDamage(request.getId(), notes);
            return;
        }
        if (request.getStatus() != RequestStatus.HANDED_OVER) {
            throw new ConflictException("This request is not awaiting a return.");
        }
        requestDao.confirmReturn(request, isOwner);
    }

    private void handleDispute(ExchangeRequest request, Map<String, Object> body) {
        String reason = stringField(body, "reason").trim();
        if (reason.length() < 10 || reason.length() > 1000 || !request.getStatus().isDisputable()) {
            throw new BadRequestException("Enter a dispute reason of 10–1000 characters for an active request.");
        }
        requestDao.openDispute(request.getId(), reason);
    }

    private String stringField(Map<String, Object> body, String key) {
        if (body == null || !body.containsKey(key) || body.get(key) == null) {
            return "";
        }
        return String.valueOf(body.get(key));
    }
}
