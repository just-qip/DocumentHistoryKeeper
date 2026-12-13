package org.acme;

import io.quarkus.test.common.WithTestResource;
import io.quarkus.test.junit.QuarkusTest;
import org.acme.fixture.TestContainerFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
@WithTestResource(TestContainerFixture.class)
class GreetingResourceTest {

    @Test
    @DisplayName("sanityCheck")
    void sanityCheck() {
        assertTrue(true, "Sanity check passed");
    }
}