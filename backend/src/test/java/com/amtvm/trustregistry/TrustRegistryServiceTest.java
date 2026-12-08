package com.amtvm.trustregistry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.amtvm.academicrecord.AcademicRecord;
import com.amtvm.academicrecord.AcademicRecordRepository;
import com.amtvm.certificate.FileStorageService;
import com.amtvm.extraction.CertificateExtractor;
import com.amtvm.institution.Institution;
import com.amtvm.institution.InstitutionRepository;
import com.amtvm.institution.VerificationChannel;
import com.amtvm.user.User;
import com.amtvm.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class TrustRegistryServiceTest {

    @Mock private AcademicRecordRepository recordRepository;
    @Mock private InstitutionRepository institutionRepository;
    @Mock private UserRepository userRepository;
    @Mock private FileStorageService storageService;
    @Mock private CertificateExtractor extractor;
    @Mock private PasswordEncoder passwordEncoder;

    private TrustRegistryService service;

    @BeforeEach
    void setUp() {
        service = new TrustRegistryService(recordRepository, institutionRepository, userRepository,
                storageService, extractor, passwordEncoder);
    }

    @Test
    @DisplayName("a new record is trimmed and starts ACTIVE")
    void createTrimsAndStartsActive() {
        Institution institution = institution(1L, "DIT");
        when(institutionRepository.findById(1L)).thenReturn(Optional.of(institution));
        when(recordRepository.existsByInstitutionIdAndRegisterNumber(1L, "21CS100")).thenReturn(false);
        when(recordRepository.save(any(AcademicRecord.class))).thenAnswer(call -> call.getArgument(0));

        AcademicRecordView view = service.create(request(1L, " 21CS100 ", "  New Student  "));

        assertEquals("21CS100", view.registerNumber());
        assertEquals("New Student", view.studentName());
        assertEquals("ACTIVE", view.recordStatus());
        assertEquals("DIT", view.institutionCode());
    }

    @Test
    @DisplayName("a duplicate register number at the same institution is rejected")
    void duplicateRegisterNumberRejected() {
        Institution institution = institution(1L, "DIT");
        when(institutionRepository.findById(1L)).thenReturn(Optional.of(institution));
        when(recordRepository.existsByInstitutionIdAndRegisterNumber(1L, "21CS100")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.create(request(1L, "21CS100", "New Student")));

        assertTrue(ex.getMessage().contains("21CS100"));
        verify(recordRepository, never()).save(any(AcademicRecord.class));
    }

    @Test
    @DisplayName("retiring a record keeps the row but stops it counting as trusted data")
    void retireKeepsRowAndMarksRetired() {
        Institution institution = institution(1L, "DIT");
        AcademicRecord record = record(7L, institution);
        when(recordRepository.findById(7L)).thenReturn(Optional.of(record));
        when(recordRepository.save(record)).thenReturn(record);

        AcademicRecordView view = service.retire(7L);

        assertEquals("RETIRED", view.recordStatus());
        assertEquals("21CS100", record.getRegisterNumber());
    }

    @Test
    @DisplayName("permanent delete removes the record when the admin password is correct")
    void deleteRemovesRecord() {
        stubAdmin("Admin@123", true);
        Institution institution = institution(1L, "DIT");
        AcademicRecord record = record(7L, institution);
        when(recordRepository.findById(7L)).thenReturn(Optional.of(record));

        service.delete(7L, "admin", "Admin@123");

        verify(recordRepository).delete(record);
    }

    @Test
    @DisplayName("a wrong admin password is rejected and nothing is deleted")
    void deleteRejectsWrongPassword() {
        stubAdmin("wrong-password", false);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.delete(7L, "admin", "wrong-password"));

        assertTrue(ex.getMessage().contains("Password is incorrect"));
        verify(recordRepository, never()).delete(any(AcademicRecord.class));
    }

    @Test
    @DisplayName("an unknown request is a clear bad request")
    void unknownRecordRejected() {
        stubAdmin("Admin@123", true);
        when(recordRepository.findById(99L)).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.delete(99L, "admin", "Admin@123"));

        assertTrue(ex.getMessage().contains("99"));
    }

    private void stubAdmin(String password, boolean matches) {
        User admin = new User("admin", "admin@amtvm.local", "Administrator", "bcrypt-hash");
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(passwordEncoder.matches(password, "bcrypt-hash")).thenReturn(matches);
    }

    private static AcademicRecordRequest request(Long institutionId, String registerNumber, String studentName) {
        return new AcademicRecordRequest(institutionId, registerNumber, studentName,
                "B.E. Computer Science", "Computer Science", new BigDecimal("8.50"), 2025, "DIT-2025-0001");
    }

    private static Institution institution(Long id, String code) {
        Institution institution = new Institution(code, code + " Institute", "UNIVERSITY",
                "Chennai", "Tamil Nadu", VerificationChannel.NONE);
        ReflectionTestUtils.setField(institution, "id", id);
        return institution;
    }

    private static AcademicRecord record(Long id, Institution institution) {
        AcademicRecord record = new AcademicRecord(institution, "21CS100", "New Student",
                "B.E. Computer Science", "Computer Science", new BigDecimal("8.50"), 2025, null);
        ReflectionTestUtils.setField(record, "id", id);
        return record;
    }
}
