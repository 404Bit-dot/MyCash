package com.mycash.modules.category.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.mycash.modules.category.entity.Category;

@Mapper
public interface CategoryMapper {

    List<Category> selectAllOrdered();
}
