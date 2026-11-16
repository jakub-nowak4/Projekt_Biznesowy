package pl.wycieczki;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Punkt startowy aplikacji. Uruchom i otwórz http://localhost:8080/api/attractions */
@SpringBootApplication
public class WycieczkiApplication {

    public static void main(String[] args) {
        SpringApplication.run(WycieczkiApplication.class, args);
    }
}
