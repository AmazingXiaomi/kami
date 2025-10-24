package com.example.card.persistence.mybatis;

import com.example.card.persistence.domain.ProjectType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ProjectTypeMapper {

    int insert(ProjectType projectType);

    int update(ProjectType projectType);

    ProjectType findById(@Param("id") Long id);

    ProjectType findByCode(@Param("code") String code);

    List<ProjectType> findAll();

    int delete(@Param("id") Long id);
}
