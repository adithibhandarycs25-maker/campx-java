package com.campx;

import com.campx.model.enums.ItemCondition;
import com.campx.model.enums.ListingCategory;
import com.campx.model.enums.ListingType;
import com.campx.model.listing.Listing;
import com.campx.model.listing.ListingFactory;
import com.campx.model.user.AdminUser;
import com.campx.model.user.StudentUser;
import com.campx.model.user.User;
import com.campx.service.ImageFileStorageService;
import com.campx.service.ValidationUtils;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainValidationAndOopTest {

    @Test
    void onlyExactBmsceAddressesPassValidationCaseInsensitively() {
        assertTrue(ValidationUtils.isCollegeEmail("student@bmsce.ac.in"));
        assertTrue(ValidationUtils.isCollegeEmail("Student@BMSCE.ac.in"));
        assertTrue(ValidationUtils.isCollegeEmail("  student@Bmsce.AC.in  "));
        assertFalse(ValidationUtils.isCollegeEmail("student@notbmsce.ac.in"));
        assertFalse(ValidationUtils.isCollegeEmail("student@bmsce.ac.in.example.com"));
        assertFalse(ValidationUtils.isCollegeEmail("student@bmsce.ac.in.evil.io"));
        assertFalse(ValidationUtils.isCollegeEmail("student@gmail.com"));
        assertFalse(ValidationUtils.isCollegeEmail("student@bmsce.ac"));
        assertFalse(ValidationUtils.isCollegeEmail("student@@bmsce.ac.in"));
        assertFalse(ValidationUtils.isCollegeEmail(""));
    }

    @Test
    void listingSubclassesCalculateFeesAndRulesPolymorphically() {
        Listing free = ListingFactory.create(ListingType.FREE, "1", "u1", "Owner", "Calc", "",
                ListingCategory.ELECTRONICS, 0, 0, ItemCondition.GOOD, "Lib", List.of(), 30, true, null, null, "t");
        Listing rent = ListingFactory.create(ListingType.RENT, "2", "u1", "Owner", "Camera", "",
                ListingCategory.ELECTRONICS, 150, 500, ItemCondition.LIKE_NEW, "Block A", List.of(), 14, true, null, null, "t");
        Listing sale = ListingFactory.create(ListingType.SALE, "3", "u1", "Owner", "Book", "",
                ListingCategory.BOOKS, 400, 0, ItemCondition.NEW, "Gate", List.of(), 30, true, null, null, "t");

        assertEquals(0, free.calculateFee(5));
        assertEquals(0, free.calculateDeposit());
        assertTrue(free.requiresDateRange());
        assertFalse(free.requiresStartDate());
        assertFalse(free.deactivatesOnCompletion());

        assertEquals(450, rent.calculateFee(3));
        assertEquals(500, rent.calculateDeposit());
        assertTrue(rent.requiresDateRange());
        assertTrue(rent.requiresStartDate());
        assertFalse(rent.deactivatesOnCompletion());

        assertEquals(400, sale.calculateFee(0));
        assertEquals(0, sale.calculateDeposit());
        assertFalse(sale.requiresDateRange());
        assertTrue(sale.deactivatesOnCompletion());

        assertTrue(ListingFactory.isValidPricingFor(ListingType.FREE, 0, 0));
        assertFalse(ListingFactory.isValidPricingFor(ListingType.FREE, 10, 0));
        assertTrue(ListingFactory.isValidPricingFor(ListingType.RENT, 100, 200));
        assertFalse(ListingFactory.isValidPricingFor(ListingType.SALE, 100, 50));
    }

    @Test
    void userSubclassesExposeModerationPrivilegesPolymorphically() {
        User student = User.create("u1", "s@bmsce.ac.in", "Stu", "S1", "BMSCE", "h", true, false, null, null, null, null, "t");
        User admin = User.create("u2", "a@bmsce.ac.in", "Adm", "A1", "BMSCE", "h", true, true, null, null, null, null, "t");

        assertInstanceOf(StudentUser.class, student);
        assertFalse(student.canModerate());
        assertTrue(student.canBeSuspended());

        assertInstanceOf(AdminUser.class, admin);
        assertTrue(admin.canModerate());
        assertFalse(admin.canBeSuspended());
    }

    @Test
    void imageMagicBytesValidationRejectsSpoofedFiles() {
        assertEquals(".jpg", ImageFileStorageService.detectImageExtension("image/jpeg", new byte[]{(byte) 0xff, (byte) 0xd8, (byte) 0xff, 0x00}));
        assertEquals(".png", ImageFileStorageService.detectImageExtension("image/png", new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10, 0}));
        assertEquals(".webp", ImageFileStorageService.detectImageExtension("image/webp", "RIFF1234WEBP".getBytes()));
        assertNull(ImageFileStorageService.detectImageExtension("image/png", "not-a-png-file".getBytes()));
        assertNull(ImageFileStorageService.detectImageExtension("image/gif", "GIF89a".getBytes()));
    }
}
