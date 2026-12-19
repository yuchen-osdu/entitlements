package org.opengroup.osdu.entitlements.v2.validation;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.opengroup.osdu.entitlements.v2.model.updategroup.UpdateGroupOperation;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class UpdateGroupPathValidatorTest {

    private static final String INVALID_PATH_MESSAGE = "Invalid Update Group Path Provided.";

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeClass
    public static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterClass
    public static void closeValidator() {
        validatorFactory.close();
    }

    @Test
    public void acceptsNamePathCaseInsensitively() {
        assertTrue(violationMessages("/name").isEmpty());
        assertTrue(violationMessages("/NAME").isEmpty());
    }

    @Test
    public void acceptsAppIdsPathCaseInsensitively() {
        assertTrue(violationMessages("/appIds").isEmpty());
        assertTrue(violationMessages("/APPIDS").isEmpty());
    }

    @Test
    public void rejectsUnsupportedPath() {
        assertEquals(Set.of(INVALID_PATH_MESSAGE), violationMessages("/description"));
    }

    @Test
    public void rejectsMissingPath() {
        assertTrue(violationMessages(null).contains(INVALID_PATH_MESSAGE));
    }

    private static Set<String> violationMessages(String path) {
        return validator.validateValue(UpdateGroupOperation.class, "path", path).stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
    }
}
