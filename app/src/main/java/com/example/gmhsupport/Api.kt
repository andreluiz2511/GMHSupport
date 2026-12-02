package com.example.gmhsupport

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class LoginRequest(
    val email: String,
    val password: String
)

data class TokenResponse(
    val token: String,
    val tipo: String?,
    val nome: String?,
    val role: String
)

data class UsuarioRequest(
    val nome: String,
    val email: String,
    val senha: String,
    val telefone: String?,
    val endereco: String?
)

data class UsuarioResponse(
    val id: Long,
    val nome: String,
    val email: String,
    val telefone: String?,
    val endereco: String?
)

data class UsuarioUpdateRequest(
    val nome: String,
    val telefone: String?,
    val endereco: String?
)

data class AlterarSenhaRequest(
    val senhaAtual: String,
    val novaSenha: String
)

data class CategoriaResponse(
    val id: Long,
    val nome: String,
    val descricao: String?,
    val valorFixo: Boolean?,
    val subcategorias: List<SubcategoriaResponse>?
)

data class SubcategoriaResponse(
    val id: Long,
    val categoriaId: Long?,
    val nome: String,
    val descricao: String?,
    val valorBase: Double
)

data class OrcamentoResponse(
    val subcategoriaId: Long?,
    val subcategoriaNome: String?,
    val valorBase: Double,
    val acrescimoPercentual: Int,
    val valorServico: Double,
    val distanciaKm: Double,
    val kmGratis: Double,
    val kmCobrados: Double,
    val precoPorKm: Double,
    val valorDeslocamento: Double,
    val total: Double,
    val distanciaMaximaKm: Double,
    val dentroDaArea: Boolean,
    val valorFixo: Boolean
)

data class ChamadoResponse(
    val id: Long,
    val usuarioId: Long?,
    val usuarioNome: String?,
    val usuarioTelefone: String?,
    val usuarioEndereco: String?,
    val tecnicoId: Long?,
    val tecnicoNome: String?,
    val categoriaId: Long?,
    val categoriaNome: String?,
    val subcategoriaId: Long?,
    val subcategoriaNome: String?,
    val statusId: Long?,
    val statusDescricao: String?,
    val titulo: String,
    val descricao: String?,
    val prioridade: String?,
    val dataAbertura: String?,
    val dataAtendimento: String?,
    val dataFechamento: String?,
    val enderecoAtendimento: String?,
    val complemento: String?,
    val latitude: Double?,
    val longitude: Double?,
    val distanciaKm: Double?,
    val valor: Double?,
    val valorServico: Double?,
    val valorDeslocamento: Double?,
    val statusPagamento: String?,
    val formaPagamento: String?,
    val valorAdicional: Double?,
    val motivoAdicional: String?,
    val statusAdicional: String?,
    val decisaoAdicional: String?,
    val statusPagamentoAdicional: String?,
    val codigoPendente: Boolean?,
    val codigoExpiraEm: String?
)

data class ChamadoCreateRequest(
    val subcategoriaId: Long,
    val titulo: String,
    val descricao: String,
    val prioridade: String,
    val latitude: Double,
    val longitude: Double,
    val enderecoAtendimento: String,
    val complemento: String?,
    val formaPagamento: String
)

data class HistoricoResponse(
    val id: Long,
    val chamadoId: Long?,
    val usuarioId: Long?,
    val usuarioNome: String?,
    val tecnicoId: Long?,
    val tecnicoNome: String?,
    val descricao: String,
    val dataRegistro: String?
)

data class MensagemRequest(
    val descricao: String
)

data class AvaliacaoRequest(
    val chamadoId: Long,
    val nota: Int,
    val comentario: String?
)

data class AvaliacaoResponse(
    val id: Long,
    val chamadoId: Long?,
    val nota: Int,
    val comentario: String?,
    val dataAvaliacao: String?
)

data class TecnicoResponse(
    val id: Long,
    val nome: String,
    val email: String,
    val especialidade: String?,
    val disponivel: Boolean?,
    val telefone: String?,
    val chavePix: String?,
    val statusCadastro: String?,
    val motivoRecusa: String?
)

data class EstatisticasResponse(
    val totalFinalizados: Long?,
    val notaMedia: Double?,
    val tempoMedioEmMinutos: Long?,
    val valorRecebido: Double?,
    val valorAReceber: Double?,
    val percentualRepasse: Int?
)

data class TecnicoCadastroRequest(
    val nome: String,
    val email: String,
    val senha: String,
    val cpf: String,
    val telefone: String,
    val dataNascimento: String,
    val especialidades: List<String>,
    val chavePix: String,
    val aceitouTermos: Boolean
)

data class AdminLoginRequest(
    val email: String,
    val senha: String
)

data class AdminLoginResponse(
    val tokenTemporario: String,
    val configurar: Boolean?,
    val segredo: String?,
    val otpauthUrl: String?,
    val emissor: String?,
    val mensagem: String?
)

data class AdminVerificarRequest(
    val tokenTemporario: String,
    val codigo: String
)

data class AdminResumoResponse(
    val nome: String?,
    val email: String?,
    val tecnicosPendentes: Long?,
    val repassesAPagar: Long?,
    val totalAPagar: Double?,
    val totalRepassado: Double?
)

data class TecnicoAdminResponse(
    val id: Long,
    val nome: String,
    val email: String,
    val cpf: String?,
    val telefone: String?,
    val dataNascimento: String?,
    val idade: Int?,
    val especialidade: String?,
    val chavePix: String?,
    val statusCadastro: String?,
    val motivoRecusa: String?,
    val dataCadastro: String?,
    val dataAnalise: String?,
    val termosAceitosEm: String?,
    val temDocumento: Boolean?,
    val documentoNome: String?,
    val documentoTipo: String?,
    val documentoTamanho: Long?,
    val documentoEnviadoEm: String?
)

data class RecusarTecnicoRequest(
    val motivo: String
)

data class RepasseResponse(
    val pagamentoId: Long,
    val chamadoId: Long?,
    val chamadoTitulo: String?,
    val tipo: String?,
    val tecnicoId: Long?,
    val tecnicoNome: String?,
    val chavePix: String?,
    val valorPago: Double?,
    val valorRepasse: Double?,
    val valorPlataforma: Double?,
    val repasseStatus: String?,
    val dataLiberado: String?,
    val dataPago: String?,
    val observacao: String?
)

data class PagarRepasseRequest(
    val observacao: String?
)

data class RepassePagoResponse(
    val tecnicoId: Long?,
    val tecnicoNome: String?,
    val chavePix: String?,
    val quantidade: Int?,
    val total: Double?
)

data class SubcategoriaAdmin(
    val id: Long,
    val categoriaId: Long?,
    val categoriaNome: String?,
    val nome: String,
    val descricao: String?,
    val valorBase: Double,
    val ativo: Boolean?
)

data class SubcategoriaAdminRequest(
    val categoriaId: Long,
    val nome: String,
    val descricao: String?,
    val valorBase: Double,
    val ativo: Boolean
)

data class SolicitarCodigoRequest(
    val descricao: String
)

data class FinalizarRequest(
    val codigo: String
)

data class CodigoResponse(
    val codigo: String?,
    val expiraEm: String?,
    val tentativasRestantes: Int?
)

data class AdicionalRequest(
    val valor: Double,
    val motivo: String
)

data class AdicionalAceitarRequest(
    val formaPagamento: String
)

data class AdicionalDecisaoRequest(
    val decisao: String
)

data class PagamentoResponse(
    val id: Long,
    val chamadoId: Long?,
    val tipo: String?,
    val valor: Double,
    val valorServico: Double?,
    val valorDeslocamento: Double?,
    val status: String,
    val meio: String?,
    val forma: String?,
    val parcelas: Int?,
    val cartaoFinal: String?,
    val bandeira: String?,
    val codigoPix: String?,
    val pixExpiraEm: String?,
    val linkPagamento: String?,
    val mensagem: String?,
    val dataCriacao: String?,
    val dataPagamento: String?
)

data class PagarRequest(
    val forma: String
)

interface ApiService {

    @POST("login")
    suspend fun login(@Body body: LoginRequest): Response<TokenResponse>

    @POST("usuario")
    suspend fun cadastrarUsuario(@Body body: UsuarioRequest): Response<UsuarioResponse>

    @GET("usuario/me")
    suspend fun meuPerfil(): Response<UsuarioResponse>

    @PUT("usuario/me")
    suspend fun atualizarPerfil(@Body body: UsuarioUpdateRequest): Response<UsuarioResponse>

    @PUT("usuario/me/senha")
    suspend fun alterarSenha(@Body body: AlterarSenhaRequest): Response<Unit>

    @GET("categoriaProblema")
    suspend fun categorias(@Query("size") quantidade: Int = 50): Response<JsonObject>

    @GET("categoriaProblema/completo")
    suspend fun categoriasCompletas(): Response<List<CategoriaResponse>>

    @GET("pagamento/orcamento")
    suspend fun orcamento(
        @Query("subcategoriaId") subcategoriaId: Long,
        @Query("prioridade") prioridade: String,
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double
    ): Response<OrcamentoResponse>

    @GET("chamado/meus")
    suspend fun meusChamados(
        @Query("size") quantidade: Int = 50,
        @Query("sort") ordem: String = "dataAbertura,desc"
    ): Response<JsonObject>

    @POST("chamado")
    suspend fun abrirChamado(@Body body: ChamadoCreateRequest): Response<ChamadoResponse>

    @GET("chamado/{id}")
    suspend fun chamado(@Path("id") id: Long): Response<ChamadoResponse>

    @POST("chamado/{id}/cancelar")
    suspend fun cancelarChamado(@Path("id") id: Long): Response<ChamadoResponse>

    @POST("chamado/{id}/mensagem")
    suspend fun enviarMensagem(@Path("id") id: Long, @Body body: MensagemRequest): Response<HistoricoResponse>

    @GET("historico-chamado/chamado/{id}")
    suspend fun historico(
        @Path("id") chamadoId: Long,
        @Query("size") quantidade: Int = 100
    ): Response<JsonObject>

    @GET("avaliacao/chamado/{id}")
    suspend fun avaliacaoDoChamado(@Path("id") chamadoId: Long): Response<AvaliacaoResponse>

    @POST("avaliacao")
    suspend fun avaliar(@Body body: AvaliacaoRequest): Response<AvaliacaoResponse>

    @GET("pagamento/chamado/{id}")
    suspend fun pagamentoDoChamado(
        @Path("id") chamadoId: Long,
        @Query("tipo") tipo: String = "principal"
    ): Response<PagamentoResponse>

    @POST("pagamento/chamado/{id}/pagar")
    suspend fun pagar(
        @Path("id") chamadoId: Long,
        @Body body: PagarRequest,
        @Query("tipo") tipo: String = "principal"
    ): Response<PagamentoResponse>

    @POST("pagamento/chamado/{id}/verificar")
    suspend fun verificarPagamento(
        @Path("id") chamadoId: Long,
        @Query("tipo") tipo: String = "principal"
    ): Response<PagamentoResponse>

    @GET("chamado/{id}/codigo")
    suspend fun codigoDoChamado(@Path("id") id: Long): Response<CodigoResponse>

    @POST("chamado/atribuidos/{id}/codigo")
    suspend fun solicitarCodigo(@Path("id") id: Long, @Body body: SolicitarCodigoRequest): Response<CodigoResponse>

    @POST("chamado/atribuidos/{id}/adicional")
    suspend fun pedirAdicional(@Path("id") id: Long, @Body body: AdicionalRequest): Response<ChamadoResponse>

    @POST("chamado/{id}/adicional/aceitar")
    suspend fun aceitarAdicional(@Path("id") id: Long, @Body body: AdicionalAceitarRequest): Response<ChamadoResponse>

    @POST("chamado/{id}/adicional/recusar")
    suspend fun recusarAdicional(@Path("id") id: Long): Response<ChamadoResponse>

    @POST("chamado/atribuidos/{id}/adicional/decisao")
    suspend fun decidirAdicional(@Path("id") id: Long, @Body body: AdicionalDecisaoRequest): Response<ChamadoResponse>

    @GET("tecnico/me")
    suspend fun tecnicoMe(): Response<TecnicoResponse>

    @GET("tecnico/me/estatisticas")
    suspend fun estatisticas(): Response<EstatisticasResponse>

    @Multipart
    @POST("tecnico/cadastro")
    suspend fun cadastrarTecnico(
        @Part("dados") dados: RequestBody,
        @Part antecedentes: MultipartBody.Part
    ): Response<TecnicoResponse>

    @Multipart
    @PUT("tecnico/me/documento")
    suspend fun reenviarCertidao(@Part antecedentes: MultipartBody.Part): Response<TecnicoResponse>

    @POST("admin/login")
    suspend fun adminLogin(@Body body: AdminLoginRequest): Response<AdminLoginResponse>

    @POST("admin/login/verificar")
    suspend fun adminVerificar(@Body body: AdminVerificarRequest): Response<TokenResponse>

    @GET("admin/resumo")
    suspend fun adminResumo(): Response<AdminResumoResponse>

    @GET("admin/tecnicos")
    suspend fun adminTecnicos(@Query("status") status: String?): Response<List<TecnicoAdminResponse>>

    @GET("admin/tecnicos/{id}/documento")
    suspend fun adminDocumento(@Path("id") id: Long): Response<ResponseBody>

    @POST("admin/tecnicos/{id}/aprovar")
    suspend fun adminAprovar(@Path("id") id: Long): Response<TecnicoAdminResponse>

    @POST("admin/tecnicos/{id}/recusar")
    suspend fun adminRecusar(@Path("id") id: Long, @Body body: RecusarTecnicoRequest): Response<TecnicoAdminResponse>

    @GET("admin/repasses")
    suspend fun adminRepasses(@Query("status") status: String): Response<List<RepasseResponse>>

    @POST("admin/repasses/tecnico/{id}/pagar")
    suspend fun adminPagarRepasse(@Path("id") tecnicoId: Long, @Body body: PagarRepasseRequest): Response<RepassePagoResponse>

    @GET("admin/subcategorias")
    suspend fun adminSubcategorias(): Response<List<SubcategoriaAdmin>>

    @PUT("admin/subcategorias/{id}")
    suspend fun adminAtualizarSubcategoria(@Path("id") id: Long, @Body body: SubcategoriaAdminRequest): Response<SubcategoriaAdmin>

    @POST("admin/subcategorias")
    suspend fun adminCriarSubcategoria(@Body body: SubcategoriaAdminRequest): Response<SubcategoriaAdmin>

    @GET("chamado/fila")
    suspend fun fila(
        @Query("size") quantidade: Int = 100,
        @Query("sort") ordem: String = "dataAbertura,asc"
    ): Response<JsonObject>

    @GET("chamado/atribuidos")
    suspend fun meusAtendimentos(
        @Query("size") quantidade: Int = 100,
        @Query("sort") ordem: String = "dataAbertura,desc"
    ): Response<JsonObject>

    @POST("chamado/atribuidos/{id}/assumir")
    suspend fun assumir(@Path("id") id: Long): Response<ChamadoResponse>

    @POST("chamado/atribuidos/{id}/finalizar")
    suspend fun finalizar(@Path("id") id: Long, @Body body: FinalizarRequest): Response<ChamadoResponse>

    @POST("chamado/{id}/aguardar")
    suspend fun aguardarUsuario(@Path("id") id: Long): Response<ChamadoResponse>
}

object RetrofitClient {

    private const val BASE_URL = "https://gmhsupport-api.onrender.com/"

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val requisicao = chain.request().newBuilder()
            Sessao.token?.let { requisicao.header("Authorization", "Bearer $it") }
            val resposta = chain.proceed(requisicao.build())

            val caminho = chain.request().url.encodedPath
            val ehLogin = caminho.endsWith("/login") || caminho.endsWith("/login/verificar")
            if (resposta.code == 401 && !ehLogin && Sessao.token != null) {
                sessaoExpirada()
            }
            resposta
        }
        .build()

    val api: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }

    private fun sessaoExpirada() {
        Sessao.sair()
        Handler(Looper.getMainLooper()).post {
            val contexto = GmhApp.instancia
            Toast.makeText(contexto, "Sua sessão expirou. Entre novamente.", Toast.LENGTH_LONG).show()
            val intent = Intent(contexto, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            contexto.startActivity(intent)
        }
    }
}

inline fun <reified T> JsonObject.lista(): List<T> {
    val array = getAsJsonObject("_embedded")?.entrySet()?.firstOrNull()?.value?.asJsonArray
        ?: getAsJsonArray("content")
        ?: return emptyList()
    return Gson().fromJson(array, object : TypeToken<List<T>>() {}.type)
}
