package co.yixiang.yshop.framework.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.*;

@Target({
        ElementType.METHOD,
        ElementType.FIELD,
        ElementType.ANNOTATION_TYPE,
        ElementType.CONSTRUCTOR,
        ElementType.PARAMETER,
        ElementType.TYPE_USE
})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Constraint(
        validatedBy = MobileValidator.class
)
public @interface Mobile {

    String message() default "Số điện thoại không hợp lệ, cần 10 số bắt đầu bằng 03, 05, 07, 08 hoặc 09";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

}
