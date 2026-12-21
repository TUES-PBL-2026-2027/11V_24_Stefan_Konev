package com.sharelab.config;

import com.sharelab.domain.model.Organization;
import com.sharelab.domain.model.OrganizationType;
import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;
import com.sharelab.domain.repository.OrganizationRepository;
import com.sharelab.domain.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds sample organizations and accounts exclusively under the 'dev' profile
 * to simulate controlled onboarding for local development and demonstrations.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);
    private static final String DEV_PASSWORD = "Password123!";

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DevDataSeeder(
            OrganizationRepository organizationRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!organizationRepository.findAll().isEmpty()) {
            log.info("DevDataSeeder skipped: organizations already exist.");
            return;
        }

        Organization sths = organizationRepository.save(new Organization(
                "Sofia Technical High School",
                OrganizationType.SCHOOL,
                "15 Tsarigradsko Shose Blvd, Sofia",
                "contact@sths.edu.bg",
                "+359 2 900 1001"
        ));

        Organization pulab = organizationRepository.save(new Organization(
                "Plovdiv University Lab",
                OrganizationType.UNIVERSITY,
                "24 Tsar Asen St, Plovdiv",
                "lab@pulab.edu.bg",
                "+359 32 900 2002"
        ));

        Organization archived = new Organization(
                "Varna Archived Institute",
                OrganizationType.OTHER,
                "10 Primorski Blvd, Varna",
                "info@archived.edu.bg",
                null
        );
        archived.deactivate();
        archived = organizationRepository.save(archived);

        String encodedPassword = passwordEncoder.encode(DEV_PASSWORD);

        userRepository.save(new User(
                "Elena Georgieva",
                "admin@sths.edu.bg",
                encodedPassword,
                UserRole.ORG_ADMIN,
                sths
        ));
        userRepository.save(new User(
                "Ivan Petrov",
                "member@sths.edu.bg",
                encodedPassword,
                UserRole.MEMBER,
                sths
        ));
        User inactiveMember = new User(
                "Nikolay Ivanov",
                "inactive.member@sths.edu.bg",
                encodedPassword,
                UserRole.MEMBER,
                sths
        );
        inactiveMember.deactivate();
        userRepository.save(inactiveMember);

        userRepository.save(new User(
                "Maria Dimitrova",
                "admin@pulab.edu.bg",
                encodedPassword,
                UserRole.ORG_ADMIN,
                pulab
        ));
        userRepository.save(new User(
                "Georgi Stoyanov",
                "member@pulab.edu.bg",
                encodedPassword,
                UserRole.MEMBER,
                pulab
        ));

        userRepository.save(new User(
                "Petar Todorov",
                "admin@archived.edu.bg",
                encodedPassword,
                UserRole.ORG_ADMIN,
                archived
        ));

        log.info("DevDataSeeder completed: seeded 3 organizations (2 active, 1 inactive) and 6 accounts.");
    }
}
