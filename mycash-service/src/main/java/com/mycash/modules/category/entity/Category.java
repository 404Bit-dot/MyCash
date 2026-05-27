package com.mycash.modules.category.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class Category {

    private Long id;
    private Long parentId;
    private String name;
    private Integer sortOrder;
    private Boolean isSystem;
}
