package br.com.softwareonline.notification;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
		// Test-only value (32 zero bytes): the decryptor fails at startup without one
		"notification.license-key-encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
class NotificationServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
