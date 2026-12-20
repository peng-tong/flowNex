package com.flownex.auth.infrastructure;

import com.flownex.auth.domain.AuthRole;
import com.flownex.auth.domain.RbacViews.ResourceRow;
import com.flownex.auth.domain.RbacViews.RoleView;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Optional;

@Mapper
public interface RbacMapper {

    String ROLE_ORDER = """
            order by case role.code
                         when 'ADMIN' then 1
                         when 'PURCHASER' then 2
                         when 'WAREHOUSE_OPERATOR' then 3
                         else 9
                     end,
                     role.code
            """;

    @Select("""
            select role.id::text as id,
                   role.code,
                   role.name,
                   (select count(*) from sys_user_role user_role
                     where user_role.role_id = role.id) as userCount,
                   (select count(*) from sys_role_resource role_resource
                     where role_resource.role_id = role.id) as resourceCount
              from sys_role role
             where role.status = 'ACTIVE'
            """ + ROLE_ORDER)
    List<RoleView> findRoleViews();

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
            select exists (
                select 1 from sys_role where code = #{code}
            )
            """)
    boolean roleCodeExists(@Param("code") String code);

    @Insert("""
            insert into sys_role (code, name, status, created_by, updated_by)
            values (#{code}, #{name}, 'ACTIVE', #{actorId}, #{actorId})
            """)
    void insertRole(
            @Param("code") String code,
            @Param("name") String name,
            @Param("actorId") long actorId
    );

    @Update("""
            update sys_role
               set name = #{name}, updated_at = now(), updated_by = #{actorId}
             where code = #{code}
            """)
    void renameRole(
            @Param("code") String code,
            @Param("name") String name,
            @Param("actorId") long actorId
    );

    @Select("""
            select count(*)
              from sys_user_role user_role
              join sys_role role on role.id = user_role.role_id
             where role.code = #{code}
            """)
    long countRoleUsers(@Param("code") String code);

    @Delete("""
            delete from sys_role_resource
             where role_id = (select id from sys_role where code = #{code})
            """)
    void deleteRoleResourcesByCode(@Param("code") String code);

    @Delete("delete from sys_role where code = #{code}")
    void deleteRole(@Param("code") String code);

    @Select("""
            select code,
                   name,
                   description,
                   type,
                   parent_code as parentCode,
                   route_path as routePath,
                   sort_no as sortNo
              from sys_resource
             order by case type when 'MENU' then 0 else 1 end,
                      sort_no,
                      code
            """)
    List<ResourceRow> findResources();

    @Select("""
            select resource.code
              from sys_role_resource role_resource
              join sys_resource resource on resource.id = role_resource.resource_id
             where role_resource.role_id = #{roleId}
             order by resource.code
            """)
    List<String> findGrantedCodes(@Param("roleId") long roleId);

    @Delete("delete from sys_role_resource where role_id = #{roleId}")
    void deleteByRole(@Param("roleId") long roleId);

    @Insert("""
            insert into sys_role_resource (role_id, resource_id, created_by)
            select #{roleId}, resource.id, #{actorId}
              from sys_resource resource
             where resource.code = #{code}
            """)
    void insertRoleResource(
            @Param("roleId") long roleId,
            @Param("code") String code,
            @Param("actorId") long actorId
    );
}
