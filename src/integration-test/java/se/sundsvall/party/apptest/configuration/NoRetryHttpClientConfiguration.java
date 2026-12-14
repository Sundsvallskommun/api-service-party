package se.sundsvall.party.apptest.configuration;

import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpComponentsClientHttpRequestFactoryBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Disables automatic retries in the Apache HttpClient 5 used by TestRestTemplate.
 * <p>
 * By default HttpClient 5 (DefaultHttpRequestRetryStrategy) silently resends idempotent requests answered with 429 or
 * 503, once after 1 second. Tests asserting on such responses would otherwise hit the service twice.
 */
@TestConfiguration
public class NoRetryHttpClientConfiguration {

	@Bean
	HttpComponentsClientHttpRequestFactoryBuilder clientHttpRequestFactoryBuilder() {
		return ClientHttpRequestFactoryBuilder.httpComponents()
			.withHttpClientCustomizer(HttpClientBuilder::disableAutomaticRetries);
	}
}
