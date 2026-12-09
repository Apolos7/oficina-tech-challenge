package br.com.fiap.oficina;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:postgresql://localhost:5432/oficina_test",
		"spring.datasource.username=test",
		"spring.datasource.password=test",
		"spring.flyway.enabled=false"
})
class OficinaApplicationTests {

	@Test
	void contextLoads() {
	}

}
