package com.flownex.auth.infrastructure;

import com.flownex.auth.domain.AuthRole;
import com.flownex.auth.domain.RolePermissionViews.PermissionDefinition;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Optional;

@Mapper
public interface RolePermissionMapper {

    @Select("""
            select id,
                   code,
                   name
              from sys_role
             where code = #{code}
               and status = 'ACTIVE'
            """)
    Optional<AuthRole> findActiveRole(@Param("code") String code);

    @Select("""
            select code,
                   description
              from sys_permission
             order by code
            """)
    List<PermissionDefinition> findPermissions();

    @Select("""
            select permission.code
              from sys_role_permission role_permission
              join sys_permission permission
                on permission.id = role_permission.permission_id
             where role_permission.role_id = #{roleId}
             order by permission.code
            """)
    List<String> findGrantedCodes(@Param("roleId") long roleId);

    @Delete("delete from sys_role_permission where role_id = #{roleId}")
    void deleteByRole(@Param("roleId") long roleId);

    @Insert("""
            insert into sys_role_permission (role_id, permission_id, created_by)
            select #{roleId}, permission.id, #{actorId}
              from sys_permission permission
             where permission.code = #{code}
            """)
    void insertRolePermission(
            @Param("roleId") long roleId,
            @Param("code") String code,
            @Param("actorId") long actorId
    );
}
