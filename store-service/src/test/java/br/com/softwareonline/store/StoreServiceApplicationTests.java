package br.com.softwareonline.store;

import br.com.softwareonline.store.auth.AuthTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.security.KeyPair;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class StoreServiceApplicationTests {

	// The JWT key pair is mandatory since Phase 1: a throwaway one for the test
	@DynamicPropertySource
	static void jwtKeys(DynamicPropertyRegistry registry) {
		KeyPair keys = AuthTestSupport.rsaKeyPair();
		registry.add("security.auth.jwt.private-key", () -> AuthTestSupport.base64(keys.getPrivate().getEncoded()));
		registry.add("security.auth.jwt.public-key", () -> AuthTestSupport.base64(keys.getPublic().getEncoded()));
	}

	// License key secrets are mandatory since Phase 4 (32 random bytes each)
	@DynamicPropertySource
	static void licenseSecrets(DynamicPropertyRegistry registry) {
		registry.add("licenses.encryption-key", () -> br.com.softwareonline.store.service.license.LicenseTestSupport.randomBase64Key());
		registry.add("licenses.fingerprint-secret", () -> br.com.softwareonline.store.service.license.LicenseTestSupport.randomBase64Key());
	}

	@Test
	void contextLoads() {
	}

}
