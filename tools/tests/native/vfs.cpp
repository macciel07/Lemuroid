#include <fcntl.h>
#include <cstdio>
#include <cassert>
#include <vector>
#include <cstring>
#include <cstdlib>
using namespace libretrodroid;
int main(){ std::vector<char> d(3000000);for(size_t i=0;i<d.size();i++)d[i]=(i*31)^(i>>8);FILE*f=fopen("./g.bin","wb");fwrite(d.data(),1,d.size(),f);fclose(f);
 int fd=open("./g.bin",O_RDONLY);std::vector<VFSFile> v;v.emplace_back("/virtual/file/path/g.3ds",fd);VFS::getInstance().initialize(std::move(v));
 auto i=VFS::getInterface();auto h=i->open("/virtual/file/path/g.3ds",1,0);auto h2=i->open("/virtual/file/path/g.3ds",1,0);assert(h&&h2);assert(i->size(h)==3000000);
 std::vector<char> b(70000);srand(1);for(int k=0;k<20000;k++){int64_t p=rand()%3000000;size_t n=rand()%70000;auto q=k%2?h:h2;assert(i->seek(q,p,0)==0);int64_t r=i->read(q,b.data(),n);int64_t w=std::min<int64_t>(n,3000000-p);assert(r==w&&!memcmp(b.data(),&d[p],w));assert(i->tell(q)==p+w);}
 assert(i->seek(h,-10,2)==0&&i->read(h,b.data(),100)==10&&i->read(h,b.data(),5)==0);assert(i->seek(h,0,0)==0&&i->seek(h,7,1)==0&&i->tell(h)==7);assert(i->write(h,"a",1)==-1);assert(!strcmp(i->get_path(h),"/virtual/file/path/g.3ds"));assert(i->close(h)==0&&i->close(h2)==0);
 auto n=i->open("./n.bin",2,0);assert(n&&i->write(n,"oi",2)==2&&i->close(n)==0);puts("leitura ok");}
