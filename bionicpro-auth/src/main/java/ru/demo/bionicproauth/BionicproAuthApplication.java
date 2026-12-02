package ru.demo.bionicproauth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class BionicproAuthApplication {

	public static void main(String[] args) {
		SpringApplication.run(BionicproAuthApplication.class, args);
	}

}
