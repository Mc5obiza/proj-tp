package com.medapp.authservice;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceApplicationTests {

	@Test
	void applicationPackageUsesRequiredRoot() {
		assertTrue(AuthServiceApplication.class.getPackageName().startsWith("com.medapp.authservice"));
	}

}
