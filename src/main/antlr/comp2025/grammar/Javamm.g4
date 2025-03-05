grammar Javamm;

@header {
    package pt.up.fe.comp2025;
}

INTEGER : [0-9]+ ;
ID : [a-zA-Z_][a-zA-Z_0-9]* ;

COMMENT : '//' ~[\r\n]* -> skip ;
COMMENT_MULT : '/*' .*? '*/' -> skip ;

WS : [ \t\n\r\f]+ -> skip ;


program
    : (importDecl)* classDecl EOF
    ;

importDecl
    : 'import' ID ('.' ID)* ';'
    ;

classDecl
    : 'class' name=ID ('extends' extended=ID)? '{' (varDecl)* methodDecl* '}'
    ;

varDecl
    : type name=ID ';'
    ;

type
    : name = 'int'
    | type '.' '.' '.'
    | type '[' ']'
    | name = 'boolean'
    | name = 'String'
    | name = 'void'
    | name = 'static'
    | name = ID
    ;

methodDecl locals[boolean isPublic=false]
    : ('public')? type name=ID '(' (param (',' param)*)? ')' '{' (varDecl)* (stmt)* stmt '}'
    | ('public')? 'static' type name=ID '(' 'String' '[' ']' name=ID ')' '{' (varDecl)* (stmt)* '}'
    ;

param
    : type name=ID
    ;

stmt
    : '{' (stmt)* '}'                               #BlockStmt
    | 'if' '(' expr ')' stmt ('else' stmt)?         #IfStmt
    | 'while' '(' expr ')' stmt                     #WhileStmt
    | 'return' expr ';'                             #ReturnStmt
    | expr ';'                                      #ExprStmt
    | ID '=' expr ';'                               #AssignStmt
    | ID '[' expr ']' '=' expr ';'                  #ArrayAssignStmt
    ;

expr
    : expr op=('*' | '/') expr                                  #BinaryOp
    | expr op=('+' | '-') expr                                  #BinaryOp
    | expr op=('==' | '!=' | '<' | '<=' | '>' | '>=') expr      #BooleanOP
    | expr op=('&&' | '||') expr                                #BooleanOP
    | expr '[' expr ']'                                         #ArrayAccess
    | expr '.' ID '(' (expr (',' expr)*)? ')'                   #MethodCall
    | expr '.' ID                                               #PropertyAccess
    | expr '.' 'length'                                         #Length
    | 'new' ID '(' ')'                                          #NewObject
    | 'new' type '[' expr ']'                                   #NewArray
    | '!' expr                                                  #Not
    | '[' (expr (',' expr)*)? ']'                               #Array
    | value = INTEGER                                           #Integer
    | value = 'true'                                            #Boolean
    | value = 'false'                                           #Boolean
    | value = 'null'                                            #Null
    | name = ID                                                 #Identifier
    | '(' expr ')'                                              #Parentheses
    | 'this'                                                    #This
    ;

