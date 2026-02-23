package com.rtls;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {"com.rtls", "com.rtls"})
public class RtlsApplication {
	public static void main(String[] args) {
		SpringApplication.run(RtlsApplication.class, args);
	}
}
