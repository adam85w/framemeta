package net.adam85w.framemeta;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * FrameMeta - a web application for reading, editing and transferring image metadata.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class FramemetaApplication {

	public static void main(String[] args) {
		SpringApplication.run(FramemetaApplication.class, args);
	}

}
