package com.mycompany.compiladoraguileraprieto;

import java.io.*;
import java.util.*;

// ============================================
// CLASE PRINCIPAL - COMPILADOR
// ============================================
public class CompiladorAguileraPrieto {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        
        System.out.println("=== COMPILADOR - UNIVERSIDAD DEL ACONCAGUA ===");
        System.out.println("Ingrese el codigo fuente (escriba 'FIN' en una linea vacia para terminar):");
        
        StringBuilder codigoFuente = new StringBuilder();
        String linea;
        
        while (scanner.hasNextLine()) {
            linea = scanner.nextLine();
            if (linea.trim().equals("FIN")) {
                break;
            }
            codigoFuente.append(linea).append("\n");
        }
        
        System.out.println("\n=== ANALISIS LEXICO ===");
        AnalizadorLexico lexico = new AnalizadorLexico(codigoFuente.toString());
        List<Token> tokens = lexico.analizar();
        
        if (lexico.tieneErrores()) {
            System.out.println("\n=== ERRORES LEXICOS ENCONTRADOS ===");
            for (String error : lexico.getErrores()) {
                System.out.println(error);
            }
        } else {
            System.out.println(">> Analisis lexico completado sin errores");
            System.out.println("\n=== TOKENS ENCONTRADOS ===");
            for (Token token : tokens) {
                System.out.println(token);
            }
        }
        
        if (!lexico.tieneErrores()) {
            System.out.println("\n=== ANALISIS SINTACTICO ===");
            AnalizadorSintactico sintactico = new AnalizadorSintactico(tokens);
            boolean exito = sintactico.analizar();
            
            if (sintactico.tieneErrores()) {
                System.out.println("\n=== ERRORES SINTACTICOS ENCONTRADOS ===");
                for (String error : sintactico.getErrores()) {
                    System.out.println(error);
                }
            } else {
                System.out.println(">> Analisis sintactico completado sin errores");
            }
            
            if (sintactico.tieneWarnings()) {
                System.out.println("\n=== ADVERTENCIAS ===");
                for (String warning : sintactico.getWarnings()) {
                    System.out.println(warning);
                }
            }
            
            System.out.println("\n=== TABLA DE SIMBOLOS ===");
            sintactico.getTablaSimbolos().imprimir();
        }
        
        scanner.close();
    }
}

// ============================================
// CLASE TOKEN
// ============================================
class Token {
    enum Tipo {
        // Palabras reservadas
        LONG, DOUBLE, IF, THEN, ELSE, WHILE, BREAK, READ, WRITE,
        // Operadores
        SUMA, RESTA, MULT, DIV,
        MAYOR, MENOR, MAYOR_IGUAL, MENOR_IGUAL, IGUAL_IGUAL, DISTINTO, DISTINTO2,
        ASIGNACION,
        // Delimitadores
        PAREN_IZQ, PAREN_DER, LLAVE_IZQ, LLAVE_DER, PUNTO_COMA, COMA,
        // Literales
        IDENTIFICADOR, CONST_ENTERA, CONST_REAL, CONST_CADENA,
        // Fin de archivo
        EOF
    }
    
    Tipo tipo;
    String lexema;
    int linea;
    int columna;
    
    public Token(Tipo tipo, String lexema, int linea, int columna) {
        this.tipo = tipo;
        this.lexema = lexema;
        this.linea = linea;
        this.columna = columna;
    }
    
    @Override
    public String toString() {
        return String.format("[%s] '%s' (linea %d, col %d)", tipo, lexema, linea, columna);
    }
}

// ============================================
// ANALIZADOR LEXICO
// ============================================
class AnalizadorLexico {
    private String codigo;
    private int pos;
    private int linea;
    private int columna;
    private List<String> errores;
    private static final int MAX_LONG_ID = 32;
    
    private static final Map<String, Token.Tipo> palabrasReservadas = new HashMap<>();
    static {
        palabrasReservadas.put("long", Token.Tipo.LONG);
        palabrasReservadas.put("double", Token.Tipo.DOUBLE);
        palabrasReservadas.put("if", Token.Tipo.IF);
        palabrasReservadas.put("then", Token.Tipo.THEN);
        palabrasReservadas.put("else", Token.Tipo.ELSE);
        palabrasReservadas.put("while", Token.Tipo.WHILE);
        palabrasReservadas.put("break", Token.Tipo.BREAK);
        palabrasReservadas.put("read", Token.Tipo.READ);
        palabrasReservadas.put("write", Token.Tipo.WRITE);
    }
    
    public AnalizadorLexico(String codigo) {
        this.codigo = codigo;
        this.pos = 0;
        this.linea = 1;
        this.columna = 1;
        this.errores = new ArrayList<>();
    }
    
    public List<Token> analizar() {
        List<Token> tokens = new ArrayList<>();
        
        while (pos < codigo.length()) {
            char c = codigo.charAt(pos);
            
            // Espacios en blanco
            if (Character.isWhitespace(c)) {
                if (c == '\n') {
                    linea++;
                    columna = 1;
                } else {
                    columna++;
                }
                pos++;
                continue;
            }
            
            // Comentarios
            if (c == '/' && pos + 1 < codigo.length()) {
                if (codigo.charAt(pos + 1) == '/') {
                    // Comentario de linea
                    saltarComentarioLinea();
                    continue;
                } else if (codigo.charAt(pos + 1) == '*') {
                    // Comentario multilinea
                    if (!saltarComentarioMultilinea()) {
                        return tokens; // Error en comentario
                    }
                    continue;
                }
            }
            
            // Identificadores y palabras reservadas
            if (Character.isLetter(c) || c == '_') {
                tokens.add(leerIdentificador());
                continue;
            }
            
            // Numeros
            if (Character.isDigit(c)) {
                tokens.add(leerNumero());
                continue;
            }
            
            // Cadenas
            if (c == '"') {
                Token cadena = leerCadena();
                if (cadena != null) {
                    tokens.add(cadena);
                }
                continue;
            }
            
            // Operadores y delimitadores
            Token token = leerOperador();
            if (token != null) {
                tokens.add(token);
                continue;
            }
            
            // Caracter invalido
            errores.add(String.format("Error lexico [linea %d, col %d]: caracter invalido '%c'", 
                                     linea, columna, c));
            pos++;
            columna++;
        }
        
        tokens.add(new Token(Token.Tipo.EOF, "", linea, columna));
        return tokens;
    }
    
    private void saltarComentarioLinea() {
        while (pos < codigo.length() && codigo.charAt(pos) != '\n') {
            pos++;
            columna++;
        }
    }
    
    private boolean saltarComentarioMultilinea() {
        int lineaInicio = linea;
        pos += 2; // Saltar /*
        columna += 2;
        
        while (pos < codigo.length() - 1) {
            if (codigo.charAt(pos) == '*' && codigo.charAt(pos + 1) == '/') {
                pos += 2;
                columna += 2;
                return true;
            }
            if (codigo.charAt(pos) == '\n') {
                linea++;
                columna = 1;
            } else {
                columna++;
            }
            pos++;
        }
        
        errores.add(String.format("Error lexico [linea %d]: comentario sin cierre", lineaInicio));
        return false;
    }
    
    private Token leerIdentificador() {
        int inicioLinea = linea;
        int inicioColumna = columna;
        StringBuilder sb = new StringBuilder();
        
        while (pos < codigo.length()) {
            char c = codigo.charAt(pos);
            if (Character.isLetterOrDigit(c) || c == '_') {
                sb.append(c);
                pos++;
                columna++;
            } else {
                break;
            }
        }
        
        String lexema = sb.toString();
        
        // Verificar longitud
        if (lexema.length() > MAX_LONG_ID) {
            errores.add(String.format("Error lexico [linea %d, col %d]: identificador '%s' excede %d caracteres", 
                                     inicioLinea, inicioColumna, lexema, MAX_LONG_ID));
        }
        
        // Verificar si es palabra reservada
        Token.Tipo tipo = palabrasReservadas.get(lexema.toLowerCase());
        if (tipo == null) {
            tipo = Token.Tipo.IDENTIFICADOR;
        }
        
        return new Token(tipo, lexema, inicioLinea, inicioColumna);
    }
    
    private Token leerNumero() {
        int inicioLinea = linea;
        int inicioColumna = columna;
        StringBuilder sb = new StringBuilder();
        boolean esReal = false;
        
        // Parte entera
        while (pos < codigo.length() && Character.isDigit(codigo.charAt(pos))) {
            sb.append(codigo.charAt(pos));
            pos++;
            columna++;
        }
        
        // Verificar punto decimal
        if (pos < codigo.length() && codigo.charAt(pos) == '.') {
            // Verificar que hay digitos despues del punto
            if (pos + 1 < codigo.length() && Character.isDigit(codigo.charAt(pos + 1))) {
                esReal = true;
                sb.append('.');
                pos++;
                columna++;
                
                // Parte decimal
                while (pos < codigo.length() && Character.isDigit(codigo.charAt(pos))) {
                    sb.append(codigo.charAt(pos));
                    pos++;
                    columna++;
                }
            }
        }
        
        Token.Tipo tipo = esReal ? Token.Tipo.CONST_REAL : Token.Tipo.CONST_ENTERA;
        return new Token(tipo, sb.toString(), inicioLinea, inicioColumna);
    }
    
    private Token leerCadena() {
        int inicioLinea = linea;
        int inicioColumna = columna;
        StringBuilder sb = new StringBuilder();
        
        pos++; // Saltar comilla inicial
        columna++;
        
        while (pos < codigo.length()) {
            char c = codigo.charAt(pos);
            
            if (c == '"') {
                pos++;
                columna++;
                return new Token(Token.Tipo.CONST_CADENA, sb.toString(), inicioLinea, inicioColumna);
            }
            
            if (c == '\n') {
                errores.add(String.format("Error lexico [linea %d, col %d]: cadena sin cerrar", 
                                         inicioLinea, inicioColumna));
                return null;
            }
            
            sb.append(c);
            pos++;
            columna++;
        }
        
        errores.add(String.format("Error lexico [linea %d, col %d]: cadena sin cerrar", 
                                 inicioLinea, inicioColumna));
        return null;
    }
    
    private Token leerOperador() {
        int inicioLinea = linea;
        int inicioColumna = columna;
        char c = codigo.charAt(pos);
        
        // Operadores de dos caracteres
        if (pos + 1 < codigo.length()) {
            char siguiente = codigo.charAt(pos + 1);
            String doble = "" + c + siguiente;
            
            Token.Tipo tipo = null;
            switch (doble) {
                case ">=": tipo = Token.Tipo.MAYOR_IGUAL; break;
                case "<=": tipo = Token.Tipo.MENOR_IGUAL; break;
                case "==": tipo = Token.Tipo.IGUAL_IGUAL; break;
                case "!=": tipo = Token.Tipo.DISTINTO; break;
                case "<>": tipo = Token.Tipo.DISTINTO2; break;
            }
            
            if (tipo != null) {
                pos += 2;
                columna += 2;
                return new Token(tipo, doble, inicioLinea, inicioColumna);
            }
        }
        
        // Operadores de un caracter
        Token.Tipo tipo = null;
        switch (c) {
            case '+': tipo = Token.Tipo.SUMA; break;
            case '-': tipo = Token.Tipo.RESTA; break;
            case '*': tipo = Token.Tipo.MULT; break;
            case '/': tipo = Token.Tipo.DIV; break;
            case '>': tipo = Token.Tipo.MAYOR; break;
            case '<': tipo = Token.Tipo.MENOR; break;
            case '=': tipo = Token.Tipo.ASIGNACION; break;
            case '(': tipo = Token.Tipo.PAREN_IZQ; break;
            case ')': tipo = Token.Tipo.PAREN_DER; break;
            case '{': tipo = Token.Tipo.LLAVE_IZQ; break;
            case '}': tipo = Token.Tipo.LLAVE_DER; break;
            case ';': tipo = Token.Tipo.PUNTO_COMA; break;
            case ',': tipo = Token.Tipo.COMA; break;
        }
        
        if (tipo != null) {
            pos++;
            columna++;
            return new Token(tipo, String.valueOf(c), inicioLinea, inicioColumna);
        }
        
        return null;
    }
    
    public boolean tieneErrores() {
        return !errores.isEmpty();
    }
    
    public List<String> getErrores() {
        return errores;
    }
}

// ============================================
// TABLA DE SIMBOLOS
// ============================================
class TablaSimbolos {
    static class Simbolo {
        String nombre;
        String tipo;
        String valor;
        String ambito;
        int lineaDeclaracion;
        boolean usado;
        boolean inicializado;
        List<Integer> lineasUso;
        
        public Simbolo(String nombre, String tipo, String ambito, int lineaDeclaracion) {
            this.nombre = nombre;
            this.tipo = tipo;
            this.valor = "-";
            this.ambito = ambito;
            this.lineaDeclaracion = lineaDeclaracion;
            this.usado = false;
            this.inicializado = false;
            this.lineasUso = new ArrayList<>();
        }
        
        public void marcarUsado(int linea) {
            this.usado = true;
            this.lineasUso.add(linea);
        }
        
        public void marcarInicializado() {
            this.inicializado = true;
        }
    }
    
    private Map<String, Simbolo> tabla;
    
    public TablaSimbolos() {
        this.tabla = new LinkedHashMap<>();
    }
    
    public boolean agregar(String nombre, String tipo, String ambito, int linea) {
        if (tabla.containsKey(nombre)) {
            return false; // Variable duplicada
        }
        tabla.put(nombre, new Simbolo(nombre, tipo, ambito, linea));
        return true;
    }
    
    public boolean existe(String nombre) {
        return tabla.containsKey(nombre);
    }
    
    public Simbolo obtener(String nombre) {
        return tabla.get(nombre);
    }
    
    public void marcarUso(String nombre, int linea) {
        if (tabla.containsKey(nombre)) {
            tabla.get(nombre).marcarUsado(linea);
        }
    }
    
    public void marcarInicializado(String nombre) {
        if (tabla.containsKey(nombre)) {
            tabla.get(nombre).marcarInicializado();
        }
    }
    
    public List<Simbolo> obtenerNoUsados() {
        List<Simbolo> noUsados = new ArrayList<>();
        for (Simbolo s : tabla.values()) {
            if (!s.usado) {
                noUsados.add(s);
            }
        }
        return noUsados;
    }
    
    public void imprimir() {
        System.out.println(String.format("%-20s %-10s %-10s %-10s %-10s %-10s %-15s", 
                                        "Nombre", "Tipo", "Valor", "Ambito", "Linea", "Usado", "Lineas de Uso"));
        System.out.println("=".repeat(95));
        
        if (tabla.isEmpty()) {
            System.out.println("(Tabla vacia - no se declararon variables)");
        } else {
            for (Simbolo s : tabla.values()) {
                String lineasUso = s.lineasUso.isEmpty() ? "-" : s.lineasUso.toString();
                String usado = s.usado ? "Si" : "No";
                System.out.println(String.format("%-20s %-10s %-10s %-10s %-10d %-10s %-15s", 
                                                s.nombre, s.tipo, s.valor, s.ambito, 
                                                s.lineaDeclaracion, usado, lineasUso));
            }
        }
        
        System.out.println("\nEstadisticas:");
        System.out.println("  Total de variables: " + tabla.size());
        System.out.println("  Variables usadas: " + (tabla.size() - obtenerNoUsados().size()));
        System.out.println("  Variables no usadas: " + obtenerNoUsados().size());
    }
}

// ============================================
// ANALIZADOR SINTACTICO
// ============================================
class AnalizadorSintactico {
    private List<Token> tokens;
    private int pos;
    private Token tokenActual;
    private List<String> errores;
    private List<String> warnings;
    private TablaSimbolos tablaSimbolos;
    private boolean dentroDeWhile;
    
    public AnalizadorSintactico(List<Token> tokens) {
        this.tokens = tokens;
        this.pos = 0;
        this.tokenActual = tokens.get(0);
        this.errores = new ArrayList<>();
        this.warnings = new ArrayList<>();
        this.tablaSimbolos = new TablaSimbolos();
        this.dentroDeWhile = false;
    }
    
    public boolean analizar() {
        try {
            programa();
            if (tokenActual.tipo != Token.Tipo.EOF) {
                error("Se esperaba fin de archivo");
            }
            
            // Generar warnings para variables no usadas
            List<TablaSimbolos.Simbolo> noUsados = tablaSimbolos.obtenerNoUsados();
            for (TablaSimbolos.Simbolo s : noUsados) {
                warnings.add(String.format("Warning [linea %d]: Variable '%s' declarada pero nunca usada", 
                                          s.lineaDeclaracion, s.nombre));
            }
            
            return !tieneErrores();
        } catch (Exception e) {
            return false;
        }
    }
    
    private void avanzar() {
        if (pos < tokens.size() - 1) {
            pos++;
            tokenActual = tokens.get(pos);
        }
    }
    
    private void consumir(Token.Tipo tipo) {
        if (tokenActual.tipo == tipo) {
            avanzar();
        } else {
            error(String.format("Se esperaba '%s' pero se encontro '%s'", tipo, tokenActual.tipo));
        }
    }
    
    private void error(String mensaje) {
        errores.add(String.format("Error sintactico [linea %d, col %d]: %s", 
                                 tokenActual.linea, tokenActual.columna, mensaje));
    }
    
    // <programa> ::= <sentencias>
    private void programa() {
        while (tokenActual.tipo != Token.Tipo.EOF) {
            sentencia();
        }
    }
    
    // <sentencia> ::= <declaracion> | <asignacion> | <lectura> | <escritura> | <if> | <while> | <break>
    private void sentencia() {
        switch (tokenActual.tipo) {
            case LONG:
            case DOUBLE:
                declaracion();
                break;
            case IDENTIFICADOR:
                asignacion();
                break;
            case READ:
                lectura();
                break;
            case WRITE:
                escritura();
                break;
            case IF:
                estructuraIf();
                break;
            case WHILE:
                estructuraWhile();
                break;
            case BREAK:
                sentenciaBreak();
                break;
            default:
                error("Se esperaba una sentencia valida");
                avanzar();
        }
    }
    
    // <declaracion> ::= <tipo> <lista_ids> ;
    private void declaracion() {
        String tipo = tokenActual.lexema;
        int lineaDeclaracion = tokenActual.linea;
        avanzar(); // Consumir tipo
        
        listaIdentificadores(tipo, lineaDeclaracion);
        consumir(Token.Tipo.PUNTO_COMA);
    }
    
    // <lista_ids> ::= ID (, ID)*
    private void listaIdentificadores(String tipo, int linea) {
        if (tokenActual.tipo == Token.Tipo.IDENTIFICADOR) {
            String nombre = tokenActual.lexema;
            
            // Verificar si ya fue declarada
            if (!tablaSimbolos.agregar(nombre, tipo, "global", linea)) {
                error(String.format("Variable '%s' ya fue declarada previamente", nombre));
            }
            
            avanzar();
            
            while (tokenActual.tipo == Token.Tipo.COMA) {
                avanzar();
                if (tokenActual.tipo == Token.Tipo.IDENTIFICADOR) {
                    nombre = tokenActual.lexema;
                    
                    // Verificar si ya fue declarada
                    if (!tablaSimbolos.agregar(nombre, tipo, "global", tokenActual.linea)) {
                        error(String.format("Variable '%s' ya fue declarada previamente", nombre));
                    }
                    
                    avanzar();
                } else {
                    error("Se esperaba un identificador despues de ','");
                }
            }
        } else {
            error("Se esperaba un identificador");
        }
    }
    
    // <asignacion> ::= ID = <expresion> ;
    private void asignacion() {
        String nombreVar = tokenActual.lexema;
        int lineaUso = tokenActual.linea;
        
        // Verificar que la variable fue declarada
        if (!tablaSimbolos.existe(nombreVar)) {
            error(String.format("Variable '%s' no ha sido declarada", nombreVar));
        } else {
            tablaSimbolos.marcarInicializado(nombreVar);
        }
        
        consumir(Token.Tipo.IDENTIFICADOR);
        consumir(Token.Tipo.ASIGNACION);
        expresion();
        consumir(Token.Tipo.PUNTO_COMA);
    }
    
    // <lectura> ::= read ( ID ) ;
    private void lectura() {
        consumir(Token.Tipo.READ);
        consumir(Token.Tipo.PAREN_IZQ);
        
        if (tokenActual.tipo == Token.Tipo.IDENTIFICADOR) {
            String nombreVar = tokenActual.lexema;
            int lineaUso = tokenActual.linea;
            
            // Verificar que la variable fue declarada
            if (!tablaSimbolos.existe(nombreVar)) {
                error(String.format("Variable '%s' no ha sido declarada", nombreVar));
            } else {
                tablaSimbolos.marcarUso(nombreVar, lineaUso);
                tablaSimbolos.marcarInicializado(nombreVar);
            }
        }
        
        consumir(Token.Tipo.IDENTIFICADOR);
        consumir(Token.Tipo.PAREN_DER);
        consumir(Token.Tipo.PUNTO_COMA);
    }
    
    // <escritura> ::= write ( <expresion> ) ;
    private void escritura() {
        consumir(Token.Tipo.WRITE);
        consumir(Token.Tipo.PAREN_IZQ);
        expresion();
        consumir(Token.Tipo.PAREN_DER);
        consumir(Token.Tipo.PUNTO_COMA);
    }
    
    // <break> ::= break ;
    private void sentenciaBreak() {
        if (!dentroDeWhile) {
            error("'break' solo puede usarse dentro de un bucle 'while'");
        }
        consumir(Token.Tipo.BREAK);
        consumir(Token.Tipo.PUNTO_COMA);
    }
    
    // <if> ::= if ( <condicion> ) then <sentencia_o_bloque> [else <sentencia_o_bloque>]
    private void estructuraIf() {
        consumir(Token.Tipo.IF);
        consumir(Token.Tipo.PAREN_IZQ);
        condicion();
        consumir(Token.Tipo.PAREN_DER);
        consumir(Token.Tipo.THEN);
        
        sentenciaOBloque();
        
        if (tokenActual.tipo == Token.Tipo.ELSE) {
            avanzar();
            sentenciaOBloque();
        }
    }
    
    // <while> ::= while ( <condicion> ) <bloque>
    private void estructuraWhile() {
        consumir(Token.Tipo.WHILE);
        consumir(Token.Tipo.PAREN_IZQ);
        condicion();
        consumir(Token.Tipo.PAREN_DER);
        
        boolean prevDentroDeWhile = dentroDeWhile;
        dentroDeWhile = true;
        bloque();
        dentroDeWhile = prevDentroDeWhile;
    }
    
    // <sentencia_o_bloque> ::= <bloque> | <sentencia>
    private void sentenciaOBloque() {
        if (tokenActual.tipo == Token.Tipo.LLAVE_IZQ) {
            bloque();
        } else {
            sentencia();
        }
    }
    
    // <bloque> ::= { <sentencias> }
    private void bloque() {
        consumir(Token.Tipo.LLAVE_IZQ);
        while (tokenActual.tipo != Token.Tipo.LLAVE_DER && tokenActual.tipo != Token.Tipo.EOF) {
            sentencia();
        }
        consumir(Token.Tipo.LLAVE_DER);
    }
    
    // <condicion> ::= <expresion> <op_relacional> <expresion>
    private void condicion() {
        expresion();
        
        if (esOperadorRelacional(tokenActual.tipo)) {
            avanzar();
            expresion();
        } else {
            error("Se esperaba un operador relacional");
        }
    }
    
    private boolean esOperadorRelacional(Token.Tipo tipo) {
        return tipo == Token.Tipo.MAYOR || tipo == Token.Tipo.MENOR ||
               tipo == Token.Tipo.MAYOR_IGUAL || tipo == Token.Tipo.MENOR_IGUAL ||
               tipo == Token.Tipo.IGUAL_IGUAL || tipo == Token.Tipo.DISTINTO ||
               tipo == Token.Tipo.DISTINTO2;
    }
    
    // <expresion> ::= <termino> ((+|-) <termino>)*
    private void expresion() {
        termino();
        
        while (tokenActual.tipo == Token.Tipo.SUMA || tokenActual.tipo == Token.Tipo.RESTA) {
            avanzar();
            termino();
        }
    }
    
    // <termino> ::= <factor> ((*|/) <factor>)*
    private void termino() {
        factor();
        
        while (tokenActual.tipo == Token.Tipo.MULT || tokenActual.tipo == Token.Tipo.DIV) {
            avanzar();
            factor();
        }
    }
    
    // <factor> ::= ID | CONSTANTE | ( <expresion> )
    private void factor() {
        switch (tokenActual.tipo) {
            case IDENTIFICADOR:
                String nombreVar = tokenActual.lexema;
                int lineaUso = tokenActual.linea;
                
                // Verificar que la variable fue declarada
                if (!tablaSimbolos.existe(nombreVar)) {
                    error(String.format("Variable '%s' no ha sido declarada", nombreVar));
                } else {
                    tablaSimbolos.marcarUso(nombreVar, lineaUso);
                }
                avanzar();
                break;
            case CONST_ENTERA:
            case CONST_REAL:
            case CONST_CADENA:
                avanzar();
                break;
            case PAREN_IZQ:
                avanzar();
                expresion();
                consumir(Token.Tipo.PAREN_DER);
                break;
            default:
                error("Se esperaba un identificador, constante o '('");
                avanzar();
        }
    }
    
    public boolean tieneErrores() {
        return !errores.isEmpty();
    }
    
    public List<String> getErrores() {
        return errores;
    }
    
    public boolean tieneWarnings() {
        return !warnings.isEmpty();
    }
    
    public List<String> getWarnings() {
        return warnings;
    }
    
    public TablaSimbolos getTablaSimbolos() {
        return tablaSimbolos;
    }
}