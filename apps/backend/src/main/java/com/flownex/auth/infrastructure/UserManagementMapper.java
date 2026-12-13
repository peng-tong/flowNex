package com.flownex.auth.infrastructure;

import com.flownex.auth.domain.AuthRole;
import com.flownex.auth.domain.ManagedUser;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Optional;

@Mapper
public interface UserManagementMapper {

    @Select("""
            select id,
                   username,
                   display_name as displayName,
                   status
              from sys_user
             where id = #{id}
            """)
    Optional<ManagedUser> findById(@Param("id") long id);

    @Select("""
            select id,
                   username,
                   display_name as displayName,
                   status
              from sys_user
             where username = #{username}
            """)
    Optional<ManagedUser> findByUsername(@Param("username") String username);

    @Select("""
            <script>
            select id,
                   username,
                   display_name as displayName,
                   status
              from sys_user
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (
                    lower(username) like concat('%', lower(#{keyword}), '%')
                    or lower(display_name) like concat('%', lower(#{keyword}), '%')
               )
            </if>
            <if test="status != null and status != ''">
               and status = #{status}
            </if>
             order by updated_at desc, id desc
             limit #{limit} offset #{offset}
            </script>
            """)
    List<ManagedUser> findPage(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
            <script>
            select count(*)
              from sys_user
             where 1 = 1
            <if test="keyword != null and keyword != ''">
               and (
                    lower(username) like concat('%', lower(#{keyword}), '%')
                    or lower(display_name) like concat('%', lower(#{keyword}), '%')
               )
            </if>
            <if test="status != null and status != ''">
               and status = #{status}
            </if>
            </script>
            """)
    long count(
            @Param("keyword") String keyword,
            @Param("status") String status
    );

    @Select("""
            select count(*)
              from sys_user
             where username = #{username}
            """)
    int countByUsername(@Param("username") String username);

    @Insert("""
            insert into sys_user (
                username,
                password_hash,
                display_name,
                status,
                created_by,
                updated_by
            )
            values (
                #{username},
                #{passwordHash},
                #{displayName},
                'ACTIVE',
                #{actorId},
                #{actorId}
            )
            """)
    void insertUser(
            @Param("username") String username,
            @Param("passwordHash") String passwordHash,
            @Param("displayName") String displayName,
            @Param("actorId") long actorId
    );

    @Update("""
            update sys_user
               set display_name = #{displayName},
                   status = #{status},
                   updated_at = now(),
                   updated_by = #{actorId}
             where id = #{id}
            """)
    void updateUser(
            @Param("id") long id,
            @Param("displayName") String displayName,
            @Param("status") String status,
            @Param("actorId") long actorId
    );

    @Update("""
            update sys_user
               set password_hash = #{passwordHash},
                   updated_at = now(),
                   updated_by = #{actorId}
             where id = #{id}
            """)
    void updatePassword(
            @Param("id") long id,
            @Param("passwordHash") String passwordHash,
            @Param("actorId") long actorId
    );

    @Select("""
            select role.id,
                   role.code,
                   role.name
              from sys_role role
             where role.status = 'ACTIVE'
             order by case role.code
                          when 'ADMIN' then 1
                          when 'PURCHASER' then 2
                          when 'WAREHOUSE_OPERATOR' then 3
                          else 9
                      end,
                      role.code
            """)
    List<AuthRole> findActiveRoles();

    @Select("""
            <script>
            select role.id,
                   role.code,
                   role.name
              from sys_role role
             where role.status = 'ACTIVE'
               and role.code in
               <foreach collection="codes" item="code" open="(" separator="," close=")">
                   #{code}
               </foreach>
            </script>
            """)
    List<AuthRole> findActiveRolesByCodes(@Param("codes") List<String> codes);

    @Select("""
            select role.code
              from sys_role role
              join sys_user_role user_role on user_role.role_id = role.id
             where user_role.user_id = #{userId}
               and role.status = 'ACTIVE'
             order by role.code
            """)
    List<String> findRoleCodes(@Param("userId") long userId);

    @Delete("delete from sys_user_role where user_id = #{userId}")
    void deleteUserRoles(@Param("userId") long userId);

    @Insert("""
            insert into sys_user_role (user_id, role_id, created_by)
            values (#{userId}, #{roleId}, #{actorId})
            """)
    void insertUserRole(
            @Param("userId") long userId,
            @Param("roleId") long roleId,
            @Param("actorId") long actorId
    );

    @Select("""
            select count(*)
              from sys_user user_account
              join sys_user_role user_role on user_role.user_id = user_account.id
              join sys_role role on role.id = user_role.role_id
             where user_account.status = 'ACTIVE'
               and role.status = 'ACTIVE'
               and role.code = 'ADMIN'
               and user_account.id <> #{excludedUserId}
            """)
    long countOtherActiveAdmins(@Param("excludedUserId") long excludedUserId);
}
