
package cn.fandit.item;

import java.time.LocalDate;

public record Item(
        long id,
        long ownerId,
        String kind,
        String title,
        int categoryId,
        int locationId,
        String color,
        String description,
        LocalDate eventDate,
        String status,
        boolean hasImage
) {}
