#pragma once

#include <chrono>
#include <mutex>
#include <string>
#include <thread>

namespace java{
namespace lang{

class String;
template <typename T> class Class;

class Object {
    public:

    virtual ~Object() = default;
    //intrinsic monitor: Java's synchronized blocks/methods lock the object's
    //monitor, which is reentrant; std::recursive_mutex gives exactly that.
    //Java never copies objects, so copies (e.g. throw *exc) get a fresh monitor.
    std::recursive_mutex j2cpp_monitor;
    Object() = default;
    Object(const Object&) : j2cpp_monitor() {}
    Object(Object&&) : j2cpp_monitor() {}
    Object& operator=(const Object&) { return *this; }
    Object& operator=(Object&&) { return *this; }
    //JVM format: getClass().getName() + "@" + Integer.toHexString(hashCode()).
    //Declared here, defined in Object.cpp (String must be complete to build
    //the result); the dynamic name comes from the j2cppClassName hook.
    virtual String* toString();
    virtual bool equals(Object* o);
    virtual int hashCode();
    //java.lang.Object.clone(); converted classes that implement Cloneable
    //(e.g. JCTree) mark their clone() as 'override', which requires a virtual
    //base declaration here
    virtual Object* clone() { return this; }
    //Java monitor waits: a real wait would park the thread; the generated
    //runtime is single-threaded, so a timed wait is a sleep and notify is a
    //no-op. Enough for code that polls with a timeout.
    void wait() {}
    void wait(long ms) {
        if (ms > 0) std::this_thread::sleep_for(std::chrono::milliseconds(ms));
        else std::this_thread::yield();
    }
    void wait(long ms, int nanos) { wait(ms); (void) nanos; }
    void notify() {}
    void notifyAll() {}

    Class<Object*>* getClass();

    virtual const char* j2cppClassName() const;

    //collection toString() support; declared here and defined in Object.cpp
    //where String is complete (Collection.h cannot include String.h:
    //String.h -> stream/Stream.h -> Collection.h)
    static String* j2cppStringFromUtf8(const std::string& utf8);
    virtual void j2cppAppendTo(std::string& out);
};

}//namespace lang
}//namespace java
