package com.flownex.auth.infrastructure;

import com.flownex.auth.domain.AuthUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Optional;
import java.util.List;

@Mapper
public interface AuthUserMapper {

    @Select("""
            select id,
                   username,
                   password_hash as passwordHash,
                   display_name as displayName,
                   status
              from sys_user
             where username = #{username}
             limit 1
            """)
    Optional<AuthUser> findByUsername(@Param("username") String username);

    @Select("""
            select id,
                   username,
                   password_hash as passwordHash,
                   display_name as displayName,
                   status
              from sys_user
             where id = #{id}
            """)
    Optional<AuthUser> findById(@Param("id") long id);

    @Select("""
            select exists (
                select 1
                  from sys_user
                 where id = #{id}
                   and status = 'ACTIVE'
            )
            """)
    boolean isActive(@Param("id") long id);

    @Select("""
            select role.code
              from sys_role role
              join sys_user_role user_role on user_role.role_id = role.id
             where user_role.user_id = #{userId}
               and role.status = 'ACTIVE'
             order by role.code
            """)
    List<String> findRoleCodes(@Param("userId") long userId);

    @Select("""
            select distinct permission.code
              from sys_permission permission
              join sys_role_permission role_permission
                on role_permission.permission_id = permission.id
              join sys_user_role user_role
                on user_role.role_id = role_permission.role_id
              join sys_role role
                on role.id = user_role.role_id
             where user_role.user_id = #{userId}
               and role.status = 'ACTIVE'
             order by permission.code
            """)
    List<String> findPermissionCodes(@Param("userId") long userId);
}
