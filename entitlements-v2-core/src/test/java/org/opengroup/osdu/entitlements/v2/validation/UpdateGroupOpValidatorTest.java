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

public class UpdateGroupOpValidatorTest {

    private static final String INVALID_OP_MESSAGE = "Invalid Update Group Op Provided.";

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
    public void acceptsReplaceCaseInsensitively() {
        assertTrue(violationMessages("replace").isEmpty());
        assertTrue(violationMessages("REPLACE").isEmpty());
    }

    @Test
    public void rejectsUnsupportedOperation() {
        assertEquals(Set.of(INVALID_OP_MESSAGE), violationMessages("add"));
    }

    @Test
    public void rejectsMissingOperation() {
        assertTrue(violationMessages(null).contains(INVALID_OP_MESSAGE));
    }

    private static Set<String> violationMessages(String operation) {
        return validator.validateValue(UpdateGroupOperation.class, "operation", operation).stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
    }
}
