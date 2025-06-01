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
SPIRAL: '...';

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
TRUE : 'true' ;
FALSE : 'false' ;
NULL : 'null' ;
THIS : 'this' ;

// Literals and Identifiers
INTEGER : '0' | [1-9] [0-9]* ;
fragment LETTER : [a-zA-ZáàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ] ;
fragment DIGIT : [0-9] ;

ID : (LETTER | '_' | '$') (LETTER | DIGIT | '_' | '$')* ;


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
    : type SPIRAL? name=ID (EQUAL expr)? SEMICOLON
    ;

varargsType
    : baseType SPIRAL                             #VarargsTypeAlt
    ;

baseType
    : name=INT                                     #IntType
    | name=BOOLEAN                                 #BooleanType
    | name=STRING                                  #StringType
    | name=VOID                                    #VoidType
    | name=ID                                      #CustomType
    ;

type
    : baseType                                   #SimpleType
    | type LBRACK RBRACK                         #ArrayType
    ;

methodDecl locals[boolean isPublic=false, boolean isStatic=false]
    : (PUBLIC {$isPublic=true;})? (STATIC {$isStatic=true;})? type name=ID LPAREN (param)? (',' param)* RPAREN LBRACE varDecl* stmt* RBRACE
    ;

param
    : varargsType name=ID                        #ParamVarargs
    | type name=ID                               #RegularParam
    ;

stmt
    : LBRACE (stmt)* RBRACE                             #BlockStmt
    | IF LPAREN expr RPAREN stmt (ELSE stmt)?           #IfStmt
    | WHILE LPAREN expr RPAREN stmt                     #WhileStmt
    | RETURN expr SEMICOLON                             #ReturnStmt
    | expr SEMICOLON                                    #ExprStmt
    | name=ID EQUAL expr SEMICOLON                      #AssignStmt
    | name=ID LBRACK expr RBRACK EQUAL expr SEMICOLON   #ArrayAssignStmt
    | expr DOT name=ID EQUAL expr SEMICOLON             #PropertyAssignStmt
    ;

expr
    : LPAREN expr RPAREN                                        #Parentheses
    | NEW type LBRACK expr RBRACK                               #NewArray
    | NEW name=ID LPAREN RPAREN                                 #NewObject
    | LBRACK (expr (COMMA expr)*)? RBRACK                       #Array
    | expr LBRACK expr RBRACK                                   #ArrayAccess
    | name=ID LPAREN (expr (COMMA expr)*)? RPAREN               #SimpleMethodCall
    | expr DOT name=ID LPAREN (expr (COMMA expr)*)? RPAREN      #MethodCall
    | expr DOT name=ID                                          #PropertyAccess
    | THIS                                                      #This
    | NOT expr                                                  #Not
    | expr op=(MUL | DIV) expr                                  #BinaryExpr
    | expr op=(ADD | SUB) expr                                  #BinaryExpr
    | expr op=(EQ | NE | LT | LE | GT | GE) expr                #BinaryExpr
    | expr op=(AND | OR) expr                                   #BinaryExpr
    | name = INTEGER                                            #IntegerLiteral
    | name = TRUE                                               #BooleanLiteral
    | name = FALSE                                              #BooleanLiteral
    | name = ID                                                 #VarRefExpr
    | name = NULL                                               #Null
    ;
