grammar Javamm;

@header {
    package pt.up.fe.comp2025;
}

// Keywords
IMPORT : 'import' ;
CLASS : 'class' ;
EXTENDS : 'extends' ;
PUBLIC : 'public' ;
STATIC : 'static' ;
VOID : 'void' ;
INT : 'int' ;
BOOLEAN : 'boolean' ;
STRING : 'String' ;
IF : 'if' ;
ELSE : 'else' ;
WHILE : 'while' ;
RETURN : 'return' ;

// Symbols
LPAREN : '(' ;
RPAREN : ')' ;
LBRACE : '{' ;
RBRACE : '}' ;
LBRACK : '[' ;
RBRACK : ']' ;
SEMICOLON : ';' ;
COMMA : ',' ;
DOT : '.' ;

// Operators
EQUAL : '=' ;
NOT : '!' ;

GT : '>' ;
LT : '<' ;
GE : '>=' ;
LE : '<=' ;
EQ : '==' ;
NE : '!=' ;

AND : '&&' ;
OR : '||' ;

ADD : '+' ;
SUB : '-' ;
MUL : '*' ;
DIV : '/' ;

// Other
NEW : 'new' ;
LENGTH : 'length' ;
TRUE : 'true' ;
FALSE : 'false' ;
NULL : 'null' ;
THIS : 'this' ;

// Literals and Identifiers
INTEGER : '0' | [1-9] [0-9]* ;
ID : [a-zA-Z_][a-zA-Z_0-9]* ;

// Comments and Whitespace
COMMENT : '//' ~[\r\n]* -> skip ;
COMMENT_MULT : '/*' .*? '*/' -> skip ;
WS : [ \t\n\r\f]+ -> skip ;

// Grammar Rules
program
    : (importDecl)* classDecl EOF
    ;

importDecl
    : IMPORT name+=ID (DOT name+=ID)* SEMICOLON
    ;

classDecl
    : CLASS name=ID (EXTENDS superName=ID)? LBRACE (varDecl)* methodDecl* RBRACE
    ;

varDecl
    : type name=ID SEMICOLON
    ;

type
    : name=INT                                  #IntType
    | type DOT DOT DOT                          #VarargsType
    | type LBRACK RBRACK                        #ArrayType
    | name=BOOLEAN                              #BooleanType
    | name=STRING                               #StringType
    | name=VOID                                 #VoidType
    | name=STATIC                               #StaticType
    | name=ID                                   #CustomType
    ;

methodDecl locals[boolean isPublic=false, boolean isStatic=false]
    : (PUBLIC {$isPublic=true;})? type name=ID LPAREN (param (COMMA param)*)? RPAREN LBRACE (varDecl)* (stmt)* stmt RBRACE
    | (PUBLIC {$isPublic=true;})? (STATIC {$isStatic=true;})? type name=ID LPAREN STRING LBRACK RBRACK name=ID RPAREN LBRACE (varDecl)* (stmt)* RBRACE
    ;

param
    : type name=ID
    ;

stmt
    : LBRACE (stmt)* RBRACE                         #BlockStmt
    | IF LPAREN expr RPAREN stmt (ELSE stmt)?       #IfStmt
    | WHILE LPAREN expr RPAREN stmt                 #WhileStmt
    | RETURN expr SEMICOLON                         #ReturnStmt
    | expr SEMICOLON                                #ExprStmt
    | name=ID EQUAL expr SEMICOLON                  #AssignStmt
    | ID LBRACK expr RBRACK EQUAL expr SEMICOLON    #ArrayAssignStmt
    ;

expr
    : expr op=(MUL | DIV) expr                                  #BinaryExpr
    | expr op=(ADD | SUB) expr                                  #BinaryExpr
    | expr op=(EQ | NE | LT | LE | GT | GE) expr                #BinaryExpr
    | expr op=(AND | OR) expr                                   #BinaryExpr
    | expr LBRACK expr RBRACK                                   #ArrayAccess
    | expr DOT name=ID LPAREN (expr (COMMA expr)*)? RPAREN      #MethodCall
    | expr DOT name=ID                                          #PropertyAccess
    | expr DOT LENGTH                                           #Length
    | NEW name=ID LPAREN RPAREN                                 #NewObject
    | NEW type LBRACK expr RBRACK                               #NewArray
    | NOT expr                                                  #Not
    | LBRACK (expr (COMMA expr)*)? RBRACK                       #Array
    | name = INTEGER                                            #IntegerLiteral
    | name = TRUE                                               #BooleanLiteral
    | name = FALSE                                              #BooleanLiteral
    | name = NULL                                               #Null
    | name = ID                                                 #VarRefExpr
    | LPAREN expr RPAREN                                        #Parentheses
    | THIS                                                      #This
    ;