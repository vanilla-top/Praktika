#include "library.h"
#include <iostream>
#include <fstream>
#include <iomanip>
#include <filesystem>
#include <stdexcept>
using namespace std;

void Library::issue_book(int id, const string& reader) {
    if (id < 1 || static_cast<size_t>(id) > books.size()) {
        cout << "Такого номера нет.\n";
        return;
    }
    auto& book = books[id - 1];
    if (!book.reader.empty()) {
        cout << "Книга уже выдана.\n";
        return;
    }
    book.reader = reader;
    save();
    cout << "Книга выдана.\n";
}
