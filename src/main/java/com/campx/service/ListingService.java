package com.campx.service;

import com.campx.dao.ListingDao;
import com.campx.dao.RequestDao;
import com.campx.exception.BadRequestException;
import com.campx.exception.ConflictException;
import com.campx.exception.ForbiddenException;
import com.campx.exception.ResourceNotFoundException;
import com.campx.model.dto.BookedDateRange;
import com.campx.model.dto.ListingView;
import com.campx.model.dto.PagedResult;
import com.campx.model.enums.ItemCondition;
import com.campx.model.enums.ListingCategory;
import com.campx.model.enums.ListingType;
import com.campx.model.enums.SortOrder;
import com.campx.model.listing.Listing;
import com.campx.model.listing.ListingFactory;
import com.campx.model.user.User;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Business logic for browsing, creating (with transactional photo rollback), checking availability,
 * and soft-deleting marketplace listings.
 */
@Service
public class ListingService {

    private final ListingDao listingDao;
    private final RequestDao requestDao;
    private final FileStorageService fileStorageService;

    public ListingService(ListingDao listingDao, RequestDao requestDao, FileStorageService fileStorageService) {
        this.listingDao = listingDao;
        this.requestDao = requestDao;
        this.fileStorageService = fileStorageService;
    }

    public PagedResult<ListingView> browse(
            String pageParam,
            String limitParam,
            String sortParam,
            String typeParam,
            String categoryParam,
            String queryParam
    ) {
        int page = clamp(parseIntOrDefault(pageParam, 1), 1, 10_000);
        int limit = clamp(parseIntOrDefault(limitParam, 12), 1, 50);
        SortOrder sortOrder = SortOrder.fromQueryParam(sortParam);
        ListingType type = ListingType.fromDbValue(typeParam).orElse(null);
        ListingCategory category = ListingCategory.fromDbValue(categoryParam).orElse(null);
        String query = ValidationUtils.truncate(ValidationUtils.trimToEmpty(queryParam), 100);

        PagedResult<Listing> raw = listingDao.findBrowse(type, category, query, sortOrder, page, limit);
        List<ListingView> views = raw.items().stream()
                .map(ListingView::from)
                .toList();
        return new PagedResult<>(views, raw.total());
    }

    public Map<String, List<BookedDateRange>> availability(String listingId) {
        return Map.of("booked", requestDao.findBookedDates(listingId));
    }

    public Map<String, String> createListing(
            User owner,
            String titleParam,
            String descriptionParam,
            String categoryParam,
            String typeParam,
            String priceParam,
            String depositParam,
            String conditionParam,
            String pickupLocationParam,
            List<MultipartFile> imageFiles
    ) {
        String title = ValidationUtils.trimToEmpty(titleParam);
        ListingType type = ListingType.fromDbValue(typeParam)
                .orElseThrow(this::invalidListingException);
        ListingCategory category = ListingCategory.fromDbValue(categoryParam)
                .orElseThrow(this::invalidListingException);
        ItemCondition condition = ItemCondition.fromDbValue(conditionParam)
                .orElseThrow(this::invalidListingException);

        int price = parseNonNegativeSafeInt(priceParam);
        int deposit = parseNonNegativeSafeInt(depositParam == null || depositParam.isBlank() ? "0" : depositParam);

        if (title.length() < 3 || title.length() > 80
                || !ListingFactory.isValidPricingFor(type, price, deposit)) {
            throw invalidListingException();
        }

        List<String> savedImages = fileStorageService.saveListingImages(imageFiles);
        String id = ValidationUtils.newId();
        try {
            listingDao.insert(
                    id,
                    owner.getId(),
                    title,
                    ValidationUtils.truncate(ValidationUtils.trimToEmpty(descriptionParam), 1000),
                    category,
                    type,
                    price,
                    deposit,
                    condition,
                    ValidationUtils.truncate(ValidationUtils.trimToEmpty(pickupLocationParam), 80),
                    savedImages,
                    Instant.now().toString()
            );
            return Map.of("_id", id);
        } catch (RuntimeException ex) {
            fileStorageService.deleteQuietly(savedImages);
            throw ex;
        }
    }

    public Map<String, String> deleteListing(User user, String listingId) {
        Listing listing = listingDao.findActiveById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found."));
        if (!listing.getOwnerId().equals(user.getId())) {
            throw new ForbiddenException("Only the listing owner can remove it.");
        }
        if (requestDao.countActiveForListing(listingId) > 0) {
            throw new ConflictException("This listing has an active request and cannot be removed yet.");
        }
        listingDao.deactivate(listingId);
        return Map.of("message", "Listing removed.");
    }

    private BadRequestException invalidListingException() {
        return new BadRequestException("Check the item name, category, type, condition, price, and deposit.");
    }

    private int parseNonNegativeSafeInt(String value) {
        if (value == null || value.isBlank()) {
            throw invalidListingException();
        }
        try {
            long parsed = Long.parseLong(value.trim());
            if (parsed < 0 || parsed > Integer.MAX_VALUE) {
                throw invalidListingException();
            }
            return (int) parsed;
        } catch (NumberFormatException ex) {
            throw invalidListingException();
        }
    }

    private int parseIntOrDefault(String value, int defaultValue) {
        if (value == null || value.isBlank()) return defaultValue;
        try {
            int parsed = Integer.parseInt(value.trim());
            return parsed == 0 ? defaultValue : parsed;
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
