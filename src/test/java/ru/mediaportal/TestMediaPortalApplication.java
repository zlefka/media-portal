package ru.mediaportal;

import org.springframework.boot.SpringApplication;

public class TestMediaPortalApplication {

    public static void main(String[] args) {
        SpringApplication.from(MediaPortalApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
