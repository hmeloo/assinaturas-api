package br.com.assinaturas.mapper;

import br.com.assinaturas.dto.request.CreateUserRequest;
import br.com.assinaturas.dto.response.UserResponse;
import br.com.assinaturas.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface UserMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    User toEntity(CreateUserRequest request);

    UserResponse toResponse(User user);
}

