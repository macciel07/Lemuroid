#include <cstring>
#include "backgroundshaders.h"
#include <cstdio>
#include <chrono>
#include <unistd.h>
using namespace libretrodroid;
#define G(r,n,...) auto n=(r(*)(__VA_ARGS__))BackgroundShaders::getProcAddress(#n)
typedef const char* const* SS;
int main(int c,char**v){
 EGLDisplay d=eglGetDisplay(EGL_DEFAULT_DISPLAY); eglInitialize(d,0,0); eglBindAPI(EGL_OPENGL_ES_API);
 EGLint ca[]={EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES3_BIT,EGL_RED_SIZE,8,EGL_ALPHA_SIZE,8,EGL_NONE};EGLConfig cf;EGLint n=0;eglChooseConfig(d,ca,&cf,1,&n);
 EGLint xa[]={EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE},pa[]={EGL_WIDTH,64,EGL_HEIGHT,64,EGL_NONE};
 auto x=eglCreateContext(d,cf,0,xa);auto s=eglCreatePbufferSurface(d,cf,pa);eglMakeCurrent(d,s,s,x);
 printf("%s / %s\n",glGetString(GL_RENDERER),glGetString(GL_VERSION));
 auto&b=BackgroundShaders::getInstance(); b.start("cache");
 G(void,glShaderSource,GLuint,GLsizei,SS,const GLint*);G(void,glCompileShader,GLuint);G(void,glGetShaderiv,GLuint,GLenum,GLint*);G(void,glDeleteShader,GLuint);G(void,glAttachShader,GLuint,GLuint);G(void,glDetachShader,GLuint,GLuint);G(void,glLinkProgram,GLuint);G(void,glGetProgramiv,GLuint,GLenum,GLint*);G(void,glGetProgramBinary,GLuint,GLsizei,GLsizei*,GLenum*,void*);G(void,glProgramBinary,GLuint,GLenum,const void*,GLsizei);G(void,glDeleteProgram,GLuint);G(void,glUseProgram,GLuint);G(void,glDrawArrays,GLenum,GLint,GLsizei);
 G(GLuint,glCreateShader,GLenum);G(GLuint,glCreateProgram);
 auto mk=[&](std::string vs,std::string fs){GLuint sh[2];const char*pre="#version 310 es\n";const char*t[2]={vs.c_str(),fs.c_str()};GLenum ty[2]={GL_VERTEX_SHADER,GL_FRAGMENT_SHADER};for(int i=0;i<2;i++){sh[i]=glCreateShader(ty[i]);const char*a[2]={pre,t[i]};GLint l[2]={16,(GLint)strlen(t[i])};glShaderSource(sh[i],2,a,l);glCompileShader(sh[i]);GLint q=0;glGetShaderiv(sh[i],GL_COMPILE_STATUS,&q);}
  GLuint p=glCreateProgram();for(GLuint h:sh)glAttachShader(p,h);glLinkProgram(p);for(GLuint h:sh){glDetachShader(p,h);glDeleteShader(h);}return p;};
 std::string V="void main(){vec2 p=vec2(float(gl_VertexID%2)*4.-1.,float(gl_VertexID/2)*4.-1.);gl_Position=vec4(p,0,1);}";
 auto fx=[&](int i,bool game){return std::string("precision highp float;out vec4 o;")+(game?"layout(binding=2,std140) uniform fs_data{vec4 k;};":"uniform vec4 k;")+"void main(){float a=0.;for(int i=0;i<40;i++)a+=sin(float(i)*gl_FragCoord.x+"+std::to_string(i)+".);o=vec4("+(game?"0.,1.,0.":"1.,0.,0.")+",1.)+k*0.+vec4(a*0.);}";};
 auto px=[&]{unsigned char q[4];glReadPixels(5,5,1,1,GL_RGBA,GL_UNSIGNED_BYTE,q);return std::to_string(q[0])+","+std::to_string(q[1])+","+std::to_string(q[2]);};
 GLuint ubo;glGenBuffers(1,&ubo);glBindBuffer(GL_UNIFORM_BUFFER,ubo);float z[4]={};glBufferData(GL_UNIFORM_BUFFER,16,z,GL_STATIC_DRAW);glBindBufferBase(GL_UNIFORM_BUFFER,2,ubo);
 GLuint h=mk(V,fx(0,false));glClear(GL_COLOR_BUFFER_BIT);glUseProgram(h);glDrawArrays(GL_TRIANGLES,0,3);printf("auxiliar na hora: %s loc=%d\n",px().c_str(),glGetUniformLocation(h,"k"));
 auto t0=std::chrono::steady_clock::now();std::vector<GLuint> ps;b.onFrame();for(int i=0;i<60;i++)ps.push_back(mk(V,fx(i+(c>1?atoi(v[1]):0),true)));
 printf("60 pedidos em %.2f ms, pendentes %u\n",std::chrono::duration<double,std::milli>(std::chrono::steady_clock::now()-t0).count(),b.getStats().pending);
 glUseProgram(ps[59]);glDrawArrays(GL_TRIANGLES,0,3);printf("logo depois: %s\n",px().c_str());
 GLint ok=0,len=0;glGetProgramiv(ps[59],GL_LINK_STATUS,&ok);glGetProgramiv(ps[59],GL_PROGRAM_BINARY_LENGTH,&len);std::vector<char> tk(len);GLenum f=0;glGetProgramBinary(ps[59],len,nullptr,&f,tk.data());
 while(b.getStats().pending)usleep(1000);printf("prontos em %.1f ms construidos %u falhas %u\n",std::chrono::duration<double,std::milli>(std::chrono::steady_clock::now()-t0).count(),b.getStats().built,b.getStats().failed);
 glDrawArrays(GL_TRIANGLES,0,3);printf("sem trocar de programa: %s\n",px().c_str());
 glUseProgram(h);glDrawArrays(GL_TRIANGLES,0,3);printf("volta ao auxiliar: %s\n",px().c_str());
 GLuint r=glCreateProgram();glProgramBinary(r,f,tk.data(),len);GLint k=0;glGetProgramiv(r,GL_LINK_STATUS,&k);glUseProgram(r);glDrawArrays(GL_TRIANGLES,0,3);printf("pela ficha: link=%d %s\n",k,px().c_str());
 tk[10]^=1;GLuint r2=glCreateProgram();glProgramBinary(r2,f,tk.data(),len);glGetProgramiv(r2,GL_LINK_STATUS,&k);printf("ficha desconhecida: link=%d\n",k);
 GLuint e=mk(V,"precision highp float;uniform fs_data{vec4 k;};void main(){erro}");glDeleteProgram(e);printf("erro de codigo: falhas %u\n",b.getStats().failed);
 GLuint q=mk(V,fx(9999,true));b.stop();printf("parada com trabalho pendente ok, gl=0x%x\n",glGetError());(void)q;}
