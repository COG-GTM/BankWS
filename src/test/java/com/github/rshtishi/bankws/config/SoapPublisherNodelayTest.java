package com.github.rshtishi.bankws.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class SoapPublisherNodelayTest {

	@Test
	public void testEndpointServerDisablesNagle() {
		assertEquals("true", System.getProperty(SoapPublisher.NODELAY_PROPERTY));
	}

}
