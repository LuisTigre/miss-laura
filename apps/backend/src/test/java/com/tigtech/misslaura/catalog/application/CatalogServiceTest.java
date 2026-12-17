package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CatalogServiceTest {

    @Autowired
    CatalogService catalog;

    private static ServiceCommand command(String name, String slug) {
        return new ServiceCommand(name, slug, null, 60, 10000, "PLN", "#c2410c", true);
    }

    @Test
    void makesASlugFromTheNameIncludingPolishLetters() {
        assertThat(catalog.create(command("Warkocze Afrykańskie Łódź", null)).slug()).isEqualTo("warkocze-afrykanskie-lodz");
    }

    @Test
    void newServicesGoToTheEndOfTheList() {
        var first = catalog.create(command("First", "first"));
        var second = catalog.create(command("Second", "second"));

        assertThat(second.sortOrder()).isGreaterThan(first.sortOrder());
        assertThat(catalog.listAll()).extracting("slug").containsExactly("first", "second");
    }

    @Test
    void refusesADuplicateSlugOnCreateAndUpdate() {
        catalog.create(command("One", "taken"));
        var other = catalog.create(command("Other", "other"));

        assertThatThrownBy(() -> catalog.create(command("Two", "taken")))
                .isInstanceOf(ApplicationException.class).extracting("status").isEqualTo(409);
        assertThatThrownBy(() -> catalog.update(other.id(), command("Other", "taken")))
                .isInstanceOf(ApplicationException.class).extracting("status").isEqualTo(409);
        assertThat(catalog.update(other.id(), command("Other renamed", "other")).name()).isEqualTo("Other renamed");
    }

    @Test
    void validatesTheFields() {
        assertThatThrownBy(() -> catalog.create(new ServiceCommand(" ", null, null, 60, 0, "PLN", "#c2410c", true)))
                .isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> catalog.create(new ServiceCommand("A", "Bad Slug", null, 60, 0, "PLN", "#c2410c", true)))
                .isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> catalog.create(new ServiceCommand("A", "a", null, 0, 0, "PLN", "#c2410c", true)))
                .isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> catalog.create(new ServiceCommand("A", "a", null, 60, -1, "PLN", "#c2410c", true)))
                .isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> catalog.create(new ServiceCommand("A", "a", null, 60, 0, "PLN", "red", true)))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void deactivatingHidesTheServiceFromThePublicListButKeepsIt() {
        var service = catalog.create(command("Hidden soon", "hidden-soon"));

        catalog.deactivate(service.id());

        assertThat(catalog.listActive()).isEmpty();
        assertThat(catalog.listAll()).hasSize(1);
        assertThat(catalog.findActiveBySlug("hidden-soon")).isEmpty();
    }

    @Test
    void reorderNeedsEveryServiceExactlyOnce() {
        var a = catalog.create(command("A", "a"));
        var b = catalog.create(command("B", "b"));

        assertThatThrownBy(() -> catalog.reorder(List.of(a.id()))).isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> catalog.reorder(List.of(a.id(), a.id()))).isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> catalog.reorder(List.of(a.id(), UUID.randomUUID()))).isInstanceOf(ApplicationException.class);
        assertThat(catalog.reorder(List.of(b.id(), a.id()))).extracting("slug").containsExactly("b", "a");
    }
}
