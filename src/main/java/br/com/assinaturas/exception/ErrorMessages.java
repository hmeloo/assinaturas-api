package br.com.assinaturas.exception;

public final class ErrorMessages {

    private ErrorMessages() {
    }

    public static final String USER_NOT_FOUND = "Usuário não encontrado";
    public static final String USER_ALREADY_EXISTS = "Usuário com este email já existe";
    public static final String SUBSCRIPTION_NOT_FOUND = "Assinatura não encontrada";
    public static final String ACTIVE_SUBSCRIPTION_EXISTS = "Usuário já possui uma assinatura ativa";
    public static final String SUBSCRIPTION_ALREADY_CANCELED = "Assinatura já está cancelada";
    public static final String SUBSCRIPTION_ACCESS_DENIED = "Usuário não tem acesso a esta assinatura";
    public static final String INVALID_PLAN = "Plano inválido";
    public static final String INVALID_START_DATE = "Data de início inválida";
    public static final String VALIDATION_ERROR = "Erro de validação";
    public static final String CONSTRAINT_VIOLATION = "Violação de constraint";
    public static final String DATA_INTEGRITY_VIOLATION = "Violação de integridade de dados";
    public static final String UNAUTHORIZED = "Não autorizado";
    public static final String FORBIDDEN = "Acesso negado";
    public static final String INVALID_ARGUMENT = "Argumento inválido";
    public static final String INVALID_UUID = "UUID inválido fornecido";
    public static final String INTERNAL_ERROR = "Erro interno do servidor";
    public static final String INVALID_REQUEST = "Requisição inválida";
    public static final String JWT_PUBLIC_KEY_INVALID_BASE64 = "Chave pública JWT (Base64) inválida";
    public static final String JWT_PUBLIC_KEY_INVALID_FORMAT = "Chave pública JWT inválida (formato inválido)";
    public static final String JWT_PUBLIC_KEY_RESOURCE_READ_ERROR = "Não foi possível ler o arquivo da chave pública JWT";
    public static final String JWT_PUBLIC_KEY_RSA_NOT_AVAILABLE = "Algoritmo RSA não disponível no ambiente";


    public static String invalidPlanWithAvailable(String availablePlans) {
        return String.format("%s. Planos disponíveis: %s", INVALID_PLAN, availablePlans);
    }

    public static String invalidStartDatePast(int days) {
        return String.format("%s. Não pode ser mais de %d dias no passado", INVALID_START_DATE, days);
    }

    public static String invalidStartDateFuture(int days) {
        return String.format("%s. Não pode ser mais de %d dias no futuro", INVALID_START_DATE, days);
    }
}
