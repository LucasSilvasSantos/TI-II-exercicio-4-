import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;

public class reconhecimento {

    private static final String SUBSCRIPTION_KEY = System.getenv("Minha chave azure (Lucas Silva)"); 
    private static final String ENDPOINT = System.getenv("Minha endpoint azure (Lucas Silva)");    

   
    private static final String DB_PATH = System.getenv("FACE_DB_PATH") != null
            ? System.getenv("FACE_DB_PATH")
            : "c:\\Users\\Lucas\\Documents\\Faculdade Lucas\\ti2\\TI2-EXERCICIO4\\codigo\\face_analysis.db"; 

    public static void main(String[] args) throws Exception {
        if (SUBSCRIPTION_KEY == null || ENDPOINT == null) {
            System.err.println("Defina AZURE_FACE_KEY e AZURE_FACE_ENDPOINT (variáveis de ambiente) antes de rodar.");
            return;
        }

        
        String defaultImageUrl = "https://br.freepik.com/fotos-gratis/retrato-de-um-jovem-barbudo-concentrado_8074591.htm#fromView=keyword&page=1&position=3&uuid=8d55a226-d62c-4786-b6fc-57ee6b5e42b2&query=Rosto"; 

        String imageUrl;
        if (args.length == 0) {
            System.out.println("Nenhum argumento fornecido. Usando URL padrão embutida.");
            imageUrl = defaultImageUrl;
        } else {
            imageUrl = args[0]; 
        }

        String json = detectFaces(imageUrl);
        System.out.println("Resposta da API:\n" + json);

        // Exibir informações de idade e cor
        exibirInformacoesPessoa(json);

        storeAnalysis(imageUrl, json);
        System.out.println("Análise salva em: " + DB_PATH);
    }

    // Método para exibir informações de idade e cor do cabelo
    public static void exibirInformacoesPessoa(String json) {
        if (json == null || json.isBlank() || json.equals("[]")) {
            System.out.println("\nNenhuma face detectada na imagem.");
            return;
        }

        try {
            // Parse simples do JSON
            String[] faces = json.split("\\{\"faceId\"");
            int faceNumber = 0;
            
            for (int i = 1; i < faces.length; i++) {
                faceNumber++;
                System.out.println("\n=== Pessoa " + faceNumber + " ===");
                
                // Extrair idade
                String faceData = faces[i];
                if (faceData.contains("\"age\":")) {
                    int ageStart = faceData.indexOf("\"age\":") + 6;
                    int ageEnd = faceData.indexOf(",", ageStart);
                    if (ageEnd == -1) ageEnd = faceData.indexOf("}", ageStart);
                    String age = faceData.substring(ageStart, ageEnd).trim();
                    System.out.println("Idade estimada: " + age + " anos");
                }
                
                // Extrair cor do cabelo
                if (faceData.contains("\"hairColor\":[")) {
                    int hairStart = faceData.indexOf("\"hairColor\":[") + 13;
                    int hairEnd = faceData.indexOf("]", hairStart);
                    String hairColors = faceData.substring(hairStart, hairEnd);
                    
                    // Encontrar a cor com maior confiança
                    String[] colors = hairColors.split("\\{");
                    double maxConfidence = 0;
                    String dominantColor = "Não identificada";
                    
                    for (String colorData : colors) {
                        if (colorData.contains("\"color\":") && colorData.contains("\"confidence\":")) {
                            int colorStart = colorData.indexOf("\"color\":\"") + 9;
                            int colorEnd = colorData.indexOf("\"", colorStart);
                            String color = colorData.substring(colorStart, colorEnd);
                            
                            int confStart = colorData.indexOf("\"confidence\":") + 13;
                            int confEnd = colorData.indexOf("}", confStart);
                            if (confEnd == -1) confEnd = colorData.length();
                            String confStr = colorData.substring(confStart, confEnd).trim();
                            double confidence = Double.parseDouble(confStr);
                            
                            if (confidence > maxConfidence) {
                                maxConfidence = confidence;
                                dominantColor = traduzirCor(color);
                            }
                        }
                    }
                    
                    System.out.println("Cor do cabelo: " + dominantColor + " (confiança: " 
                        + String.format("%.2f", maxConfidence * 100) + "%)");
                }
                
                // Verificar se está careca
                if (faceData.contains("\"bald\":")) {
                    int baldStart = faceData.indexOf("\"bald\":") + 7;
                    int baldEnd = faceData.indexOf(",", baldStart);
                    if (baldEnd == -1) baldEnd = faceData.indexOf("}", baldStart);
                    String baldStr = faceData.substring(baldStart, baldEnd).trim();
                    double baldConfidence = Double.parseDouble(baldStr);
                    
                    if (baldConfidence > 0.5) {
                        System.out.println("Calvície: Sim (confiança: " 
                            + String.format("%.2f", baldConfidence * 100) + "%)");
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Erro ao processar informações da pessoa: " + e.getMessage());
        }
    }

    // Método auxiliar para traduzir cores do inglês
    private static String traduzirCor(String cor) {
        switch (cor.toLowerCase()) {
            case "black": return "Preto";
            case "brown": return "Castanho";
            case "blond": return "Loiro";
            case "red": return "Ruivo";
            case "gray": return "Grisalho";
            case "white": return "Branco";
            case "other": return "Outra";
            default: return cor;
        }
    }

   
    public static String detectFaces(String imageUrl) throws Exception {
        
        String uri = ENDPOINT + "/face/v1.0/detect"
            + "?returnFaceId=true&returnFaceLandmarks=false"
            + "&returnFaceAttributes=age,hair";

        String body = "{\"url\":\"" + imageUrl + "\"}";

        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(uri))
            .header("Ocp-Apim-Subscription-Key", SUBSCRIPTION_KEY)  
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        int status = response.statusCode();
        if (status / 100 != 2) {
          
            throw new IOException("Erro HTTP: " + status + " -> " + response.body());
        }
        return response.body();
    }

  
    public static void storeAnalysis(String imageUrl, String json) {
        String url = "jdbc:sqlite:" + DB_PATH;
        
        // SQL para criar as tabelas
        String createPessoaTable = "CREATE TABLE IF NOT EXISTS pessoa ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "face_id TEXT NOT NULL UNIQUE,"
                + "idade REAL,"
                + "cor_cabelo TEXT,"
                + "confianca_cor REAL,"
                + "calvicie REAL,"
                + "image_url TEXT,"
                + "data_deteccao TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                + ");";
        
        String createAnaliseTable = "CREATE TABLE IF NOT EXISTS analise_completa ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "image_url TEXT NOT NULL,"
                + "total_faces INTEGER,"
                + "json_resposta TEXT,"
                + "data_analise TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                + ");";

        int faceCount = 0;
        if (json != null && !json.isBlank()) {
            faceCount = json.split("\"faceId\"").length - 1;
            if (faceCount < 0) faceCount = 0;
        }

        try (Connection conn = DriverManager.getConnection(url)) {
            // Criar tabelas
            try (Statement stmt = conn.createStatement()) {
                stmt.execute(createPessoaTable);
                stmt.execute(createAnaliseTable);
            }
            
            // Salvar análise completa
            String insertAnalise = "INSERT INTO analise_completa(image_url, total_faces, json_resposta) VALUES(?,?,?);";
            try (PreparedStatement pstmt = conn.prepareStatement(insertAnalise)) {
                pstmt.setString(1, imageUrl);
                pstmt.setInt(2, faceCount);
                pstmt.setString(3, json);
                pstmt.executeUpdate();
            }
            
            // Salvar cada pessoa detectada
            if (json != null && !json.isBlank() && !json.equals("[]")) {
                salvarPessoas(conn, json, imageUrl);
            }
            
        } catch (SQLException e) {
            System.err.println("Erro ao salvar análise no DB: " + e.getMessage());
        }
    }
    
    // Método auxiliar para salvar dados de cada pessoa
    private static void salvarPessoas(Connection conn, String json, String imageUrl) {
        String insertPessoa = "INSERT OR REPLACE INTO pessoa(face_id, idade, cor_cabelo, confianca_cor, calvicie, image_url) VALUES(?,?,?,?,?,?);";
        
        try {
            String[] faces = json.split("\\{\"faceId\"");
            
            for (int i = 1; i < faces.length; i++) {
                String faceData = faces[i];
                
                // Extrair face_id
                int idStart = faceData.indexOf(":\"") + 2;
                int idEnd = faceData.indexOf("\"", idStart);
                String faceId = faceData.substring(idStart, idEnd);
                
                // Extrair idade
                Double idade = null;
                if (faceData.contains("\"age\":")) {
                    int ageStart = faceData.indexOf("\"age\":") + 6;
                    int ageEnd = faceData.indexOf(",", ageStart);
                    if (ageEnd == -1) ageEnd = faceData.indexOf("}", ageStart);
                    String ageStr = faceData.substring(ageStart, ageEnd).trim();
                    idade = Double.parseDouble(ageStr);
                }
                
                // Extrair cor do cabelo e confiança
                String corCabelo = null;
                Double confiancaCor = null;
                if (faceData.contains("\"hairColor\":[")) {
                    int hairStart = faceData.indexOf("\"hairColor\":[") + 13;
                    int hairEnd = faceData.indexOf("]", hairStart);
                    String hairColors = faceData.substring(hairStart, hairEnd);
                    
                    String[] colors = hairColors.split("\\{");
                    double maxConfidence = 0;
                    
                    for (String colorData : colors) {
                        if (colorData.contains("\"color\":") && colorData.contains("\"confidence\":")) {
                            int colorStart = colorData.indexOf("\"color\":\"") + 9;
                            int colorEnd = colorData.indexOf("\"", colorStart);
                            String color = colorData.substring(colorStart, colorEnd);
                            
                            int confStart = colorData.indexOf("\"confidence\":") + 13;
                            int confEnd = colorData.indexOf("}", confStart);
                            if (confEnd == -1) confEnd = colorData.length();
                            String confStr = colorData.substring(confStart, confEnd).trim();
                            double confidence = Double.parseDouble(confStr);
                            
                            if (confidence > maxConfidence) {
                                maxConfidence = confidence;
                                corCabelo = traduzirCor(color);
                                confiancaCor = confidence;
                            }
                        }
                    }
                }
                
                // Extrair calvície
                Double calvicie = null;
                if (faceData.contains("\"bald\":")) {
                    int baldStart = faceData.indexOf("\"bald\":") + 7;
                    int baldEnd = faceData.indexOf(",", baldStart);
                    if (baldEnd == -1) baldEnd = faceData.indexOf("}", baldStart);
                    String baldStr = faceData.substring(baldStart, baldEnd).trim();
                    calvicie = Double.parseDouble(baldStr);
                }
                
                // Inserir no banco
                try (PreparedStatement pstmt = conn.prepareStatement(insertPessoa)) {
                    pstmt.setString(1, faceId);
                    if (idade != null) pstmt.setDouble(2, idade);
                    else pstmt.setNull(2, Types.REAL);
                    
                    if (corCabelo != null) pstmt.setString(3, corCabelo);
                    else pstmt.setNull(3, Types.VARCHAR);
                    
                    if (confiancaCor != null) pstmt.setDouble(4, confiancaCor);
                    else pstmt.setNull(4, Types.REAL);
                    
                    if (calvicie != null) pstmt.setDouble(5, calvicie);
                    else pstmt.setNull(5, Types.REAL);
                    
                    pstmt.setString(6, imageUrl);
                    pstmt.executeUpdate();
                }
            }
        } catch (Exception e) {
            System.err.println("Erro ao processar faces: " + e.getMessage());
        }
    }
}