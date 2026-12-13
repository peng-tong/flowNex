package com.flownex.auth.infrastructure;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AdminBootstrapMapper {

    @Insert("""
            insert into sys_user (username, password_hash, display_name, status)
            values (#{username}, #{passwordHash}, #{displayName}, 'ACTIVE')
            on conflict (username) do nothing
            """)
    int insertIfAbsent(
            @Param("username") String username,
            @Param("passwordHash") String passwordHash,
            @Param("displayName") String displayName
    );

    @Insert("""
            insert into sys_user_role (user_id, role_id)
            select user_account.id, role.id
              from sys_user user_account
              join sys_role role on role.code = 'ADMIN'
             where user_account.username = #{username}
            on conflict do nothing
            """)
    int assignAdminRole(@Param("username") String username);
}
