package com.amtvm.config;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.amtvm.academicrecord.AcademicRecord;
import com.amtvm.academicrecord.AcademicRecordRepository;
import com.amtvm.institution.Institution;
import com.amtvm.institution.InstitutionRepository;
import com.amtvm.institution.VerificationChannel;
import com.amtvm.user.Role;
import com.amtvm.user.RoleRepository;
import com.amtvm.user.User;
import com.amtvm.user.UserRepository;

/**
 * Seeds the minimum data needed to use the application.
 *
 * <p><strong>All institutions and academic records created here are MOCK data.</strong>
 * They exist only to demonstrate the verification workflow and are never presented
 * as real institutional records. Seeding is idempotent: nothing is duplicated on
 * restart.</p>
 */
@Component
@Order(1)
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final InstitutionRepository institutionRepository;
    private final AcademicRecordRepository academicRecordRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(RoleRepository roleRepository,
                      UserRepository userRepository,
                      InstitutionRepository institutionRepository,
                      AcademicRecordRepository academicRecordRepository,
                      PasswordEncoder passwordEncoder) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.institutionRepository = institutionRepository;
        this.academicRecordRepository = academicRecordRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Role adminRole = roleRepository.findByName("ROLE_ADMIN")
                .orElseGet(() -> roleRepository.save(new Role("ROLE_ADMIN")));
        Role verifierRole = roleRepository.findByName("ROLE_VERIFIER")
                .orElseGet(() -> roleRepository.save(new Role("ROLE_VERIFIER")));

        seedUsers(adminRole, verifierRole);

        if (institutionRepository.count() == 0) {
            seedInstitutionsAndRecords();
        }
    }

    private void seedUsers(Role adminRole, Role verifierRole) {
        if (!userRepository.existsByUsername("admin")) {
            User admin = new User("admin", "admin@amtvm.local", "AMTVM Administrator",
                    passwordEncoder.encode("Admin@123"));
            // Separation of duties: the administrator manages users, trusted records and
            // the certificate library. Verification is performed by verifier accounts.
            admin.addRole(adminRole);
            userRepository.save(admin);
            log.info("Seeded mock user 'admin' (see README for the demo password)");
        } else {
            removeVerifierRoleFromAdmin();
        }

        if (!userRepository.existsByUsername("verifier")) {
            User verifier = new User("verifier", "verifier@amtvm.local", "HR Verification Officer",
                    passwordEncoder.encode("Verifier@123"));
            verifier.addRole(verifierRole);
            userRepository.save(verifier);
            log.info("Seeded mock user 'verifier' (see README for the demo password)");
        }
    }

    /**
     * Older databases seeded the administrator with both roles. Running a
     * verification is a verifier action, so remove the stale extra role.
     */
    private void removeVerifierRoleFromAdmin() {
        userRepository.findByUsername("admin").ifPresent(admin -> {
            boolean removed = admin.getRoles().removeIf(role -> "ROLE_VERIFIER".equals(role.getName()));
            if (removed) {
                userRepository.save(admin);
                log.info("Removed the verifier role from 'admin': administrators no longer verify");
            }
        });
    }

    private void seedInstitutionsAndRecords() {
        Institution dit = institutionRepository.save(new Institution(
                "DIT", "Demo Institute of Technology", "UNIVERSITY",
                "Chennai", "Tamil Nadu", VerificationChannel.API));

        Institution sce = institutionRepository.save(new Institution(
                "SCE", "Sample College of Engineering", "COLLEGE",
                "Coimbatore", "Tamil Nadu", VerificationChannel.MANUAL));

        Institution mis = institutionRepository.save(new Institution(
                "MIS", "Mock Institute of Science", "UNIVERSITY",
                "Bengaluru", "Karnataka", VerificationChannel.NONE));

        academicRecordRepository.save(new AcademicRecord(dit, "21CS001", "Arun Kumar",
                "B.E. Computer Science", "Computer Science", new BigDecimal("8.80"), 2025, "DIT-2025-0001"));
        academicRecordRepository.save(new AcademicRecord(dit, "21CS002", "Divya R",
                "B.E. Computer Science", "Computer Science", new BigDecimal("9.10"), 2025, "DIT-2025-0002"));
        academicRecordRepository.save(new AcademicRecord(dit, "21EC010", "Rahul Menon",
                "B.E. Electronics and Communication", "Electronics", new BigDecimal("7.95"), 2024, "DIT-2024-0010"));
        // Extra demo record for the personal certificate walkthrough.
        academicRecordRepository.save(new AcademicRecord(dit, "21CS099", "Pragadeesh",
                "B.E. Computer Science", "Computer Science", new BigDecimal("8.90"), 2025, "DIT-2025-0099"));

        academicRecordRepository.save(new AcademicRecord(sce, "22ME045", "Priya S",
                "B.E. Mechanical Engineering", "Mechanical", new BigDecimal("8.25"), 2025, "SCE-2025-0045"));
        academicRecordRepository.save(new AcademicRecord(sce, "22IT033", "Karthik V",
                "B.Tech Information Technology", "Information Technology", new BigDecimal("7.60"), 2025, "SCE-2025-0033"));

        academicRecordRepository.save(new AcademicRecord(mis, "20CS100", "Sneha M",
                "B.Sc Computer Science", "Computer Science", new BigDecimal("8.05"), 2024, "MIS-2024-0100"));

        log.info("Seeded 3 MOCK institutions and 7 MOCK academic records");
    }
}
