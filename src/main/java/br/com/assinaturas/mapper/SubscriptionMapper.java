package br.com.assinaturas.mapper;

import br.com.assinaturas.dto.response.SubscriptionResponse;
import br.com.assinaturas.entity.Subscription;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface SubscriptionMapper {

    @Mapping(target = "hasAccess", expression = "java(subscription.hasAccess())")
    SubscriptionResponse toResponse(Subscription subscription);
}

