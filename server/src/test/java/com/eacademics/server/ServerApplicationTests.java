package com.eacademics.server;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
		"JWT_SECRET_BASE64=ZWNhbXB1cy10ZXN0LWp3dC1zZWNyZXQta2V5LTMyYnk="
})
class ServerApplicationTests {

	@Test
	void contextLoads() {
	}

}
