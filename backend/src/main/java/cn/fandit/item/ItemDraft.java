package cn.fandit.item;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.UUID;

public record ItemDraft(
        @NotNull
        @Pattern(regexp = "LOST|FOUND")
        String kind,

        @NotBlank
        @Size(max = 60)
        String title,

        @Min(1)
        @Max(5)
        int categoryId,

        @Min(1)
        @Max(6)
        int locationId,

        @NotBlank
        @Size(max = 20)
        String color,

        @NotBlank
        @Size(max = 300)
        String description,

        @NotNull
        @PastOrPresent
        LocalDate eventDate,

        UUID imageId
) {

    /**
     * 兼容原有不带图片的构造方式。
     */
    public ItemDraft(
            String kind,
            String title,
            int categoryId,
            int locationId,
            String color,
            String description,
            LocalDate eventDate
    ) {
        this(
                kind,
                title,
                categoryId,
                locationId,
                color,
                description,
                eventDate,
                null
        );
    }
}